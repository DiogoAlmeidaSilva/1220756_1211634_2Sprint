package pt.psoft.g1.psoftg1.genremanagement;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.fridujo.rabbitmq.mock.compatibility.MockConnectionFactoryFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.AmqpAdmin;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.rabbit.connection.CachingConnectionFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.support.GenericApplicationContext;
import org.springframework.transaction.support.TransactionTemplate;
import pt.psoft.g1.psoftg1.LMSReaders;
import pt.psoft.g1.psoftg1.bootstrapping.Bootstrapper;
import pt.psoft.g1.psoftg1.exceptions.NotFoundException;
import pt.psoft.g1.psoftg1.genremanagement.api.GenreMergedAMQP;
import pt.psoft.g1.psoftg1.genremanagement.model.Genre;
import pt.psoft.g1.psoftg1.genremanagement.repositories.GenreRepository;
import pt.psoft.g1.psoftg1.genremanagement.services.GenreMergeService;
import pt.psoft.g1.psoftg1.readermanagement.api.ReaderViewAMQP;
import pt.psoft.g1.psoftg1.readermanagement.model.ReaderDetails;
import pt.psoft.g1.psoftg1.readermanagement.repositories.ReaderRepository;
import pt.psoft.g1.psoftg1.readermanagement.services.CreateReaderRequest;
import pt.psoft.g1.psoftg1.readermanagement.services.ReaderAccountService;
import pt.psoft.g1.psoftg1.readermanagement.services.ReaderService;
import pt.psoft.g1.psoftg1.replication.ReaderEventFactory;
import pt.psoft.g1.psoftg1.replication.ReaderReplicationService;
import pt.psoft.g1.psoftg1.shared.services.ForbiddenNameService;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Two replicas, each with its own database, connected by an in-memory RabbitMQ where the test plays the part of
 * lms-books-command.
 */
class GenreMergeTest {
    private static final com.rabbitmq.client.ConnectionFactory BROKER = MockConnectionFactoryFactory.build();

    private static ConfigurableApplicationContext replica1;
    private static ConfigurableApplicationContext replica2;

    @BeforeAll
    static void startReplicas() {
        replica1 = start("readers_1");
        replica2 = start("readers_2");
    }

    @AfterAll
    static void stopReplicas() {
        replica1.close();
        replica2.close();
    }

    private static ConfigurableApplicationContext start(String database) {
        final ApplicationContextInitializer<GenericApplicationContext> mockBroker = context -> context
                .registerBean(ConnectionFactory.class, () -> {
                    final CachingConnectionFactory factory = new CachingConnectionFactory(BROKER);
                    factory.setPublisherConfirmType(CachingConnectionFactory.ConfirmType.SIMPLE);
                    return factory;
                });
        return new SpringApplicationBuilder(LMSReaders.class).initializers(mockBroker).run("--server.port=0",
                "--spring.datasource.url=jdbc:h2:mem:" + database, "--spring.jmx.enabled=false",
                "--spring.sql.init.mode=never", "--spring.jpa.hibernate.ddl-auto=update",
                "--file.upload-dir=target/test-uploads", "--lms.outbox.delay=50ms");
    }

    @Test
    void mergeChangesTheInterestsInEveryReplica() throws Exception {
        createGenres("Sci-Fi", "Science Fiction", "Romance");
        final String both = createReader("both@mail.com", "Sci-Fi", "Romance", "Science Fiction");
        final String other = createReader("other@mail.com", "Romance");
        await(() -> interestsOf(replica2, both) != null && interestsOf(replica2, other) != null);
        final Supplier<JsonNode> events = listen("LMS.readers", "READER_UPDATED", "GENRE_MERGED");

        sendMerge("Sci-Fi", "Science Fiction", 1000);

        final List<String> expected = List.of("Romance", "Science Fiction");
        await(() -> isMerged(replica1, "Sci-Fi") && isMerged(replica2, "Sci-Fi"));
        for (ConfigurableApplicationContext replica : List.of(replica1, replica2)) {
            assertEquals(expected, interestsOf(replica, both));
            assertEquals(List.of("Romance"), interestsOf(replica, other));
        }

        // lms-reader-query only needs the event of the reader, and it is sent only once
        final JsonNode reader = events.get();
        assertEquals(both, reader.get("readerNumber").asText());
        assertEquals(1, reader.get("version").asLong());
        assertEquals(2, reader.get("interestList").size());
        assertEquals("Sci-Fi", events.get().get("redundantGenre").asText());
        assertNull(events.get());

        sendMerge("Sci-Fi", "Science Fiction", 1000);
        assertNull(events.get(), "repeated merge");
        assertThrows(NotFoundException.class, () -> createReader("late@mail.com", "Sci-Fi"));

        // a new replica also learns about the merge
        try (ConfigurableApplicationContext replica3 = start("readers_3")) {
            assertTrue(isMerged(replica3, "Sci-Fi"));
            assertEquals(expected, interestsOf(replica3, both));
        }
    }

    @Test
    void mergeDoesNotPublishReadersThatWaitForTheirAccount() throws Exception {
        createGenres("Poems", "Poetry");
        final String number = createPendingReader("pending@mail.com", "Poems");
        final Supplier<JsonNode> events = listen("LMS.readers", "READER_UPDATED");

        sendMerge("Poems", "Poetry", 1000);

        await(() -> List.of("Poetry").equals(interestsOf(replica1, number)));
        assertNull(events.get());
    }

    @Test
    void lateEventsWithTheMergedGenreUseTheOtherOne() throws Exception {
        createGenres("Crime", "Mystery");
        final String number = createReader("ana@mail.com", "Crime");
        final String lateEvent = inTransaction(replica1, () -> {
            final ReaderDetails reader = replica1.getBean(ReaderRepository.class).findByReaderNumber(number)
                    .orElseThrow();
            return toJson(replica1.getBean(ReaderEventFactory.class).toEvent(reader));
        }).replace(number, "2020/77");

        // the target of a merge can also be unknown here
        sendMerge("Crime", "Detective Stories", 1000);
        await(() -> List.of("Detective Stories").equals(interestsOf(replica2, number)));

        replica1.getBean(RabbitTemplate.class).convertAndSend("LMS.readers", "READER_CREATED", lateEvent);
        await(() -> interestsOf(replica2, "2020/77") != null);
        assertEquals(List.of("Detective Stories"), interestsOf(replica2, "2020/77"));
    }

    @Test
    void mergeKeepsAnEditThatIsStillOnItsWay() throws Exception {
        createGenres("Thrillers", "Suspense");
        final String number = createReader("edit@mail.com", "Thrillers");
        await(() -> interestsOf(replica2, number) != null);
        final ReaderViewAMQP edit = inTransaction(replica2, () -> replica2.getBean(ReaderEventFactory.class)
                .toEvent(replica2.getBean(ReaderRepository.class).findByReaderNumber(number).orElseThrow()));
        edit.setPhoneNumber("929292929");
        edit.setVersion(1L);
        edit.setModifiedAt(edit.getModifiedAt() + 1);
        edit.setModifiedBy("replica2");
        assertTrue(replica2.getBean(ReaderReplicationService.class).apply(edit));

        sendMergeTo(replica1, "Thrillers", "Suspense");
        await(() -> isMerged(replica2, "Thrillers"));
        replica1.getBean(ReaderReplicationService.class).apply(edit);

        for (ConfigurableApplicationContext replica : List.of(replica1, replica2))
            await(() -> inTransaction(replica, () -> {
                final ReaderDetails reader = replica.getBean(ReaderRepository.class).findByReaderNumber(number)
                        .orElseThrow();
                return "929292929".equals(reader.getPhoneNumber()) && reader.getVersion() == 2
                        && "Suspense".equals(reader.getInterestList().get(0).getGenre());
            }));
    }

    /** The queue is read by any of the replicas, so this is used when it matters which one makes the merge. */
    private static void sendMergeTo(ConfigurableApplicationContext replica, String redundant, String target) {
        replica.getBean(GenreMergeService.class)
                .applyAndPublish(new GenreMergedAMQP(redundant, target, 1000L, "books-replica"));
    }

    @Test
    void bootstrapUsesTheGenreThatReplacedTheInitialOne() throws Exception {
        createGenres("Fantasia", "Fantasy");
        sendMerge("Fantasia", "Fantasy", 1000);
        await(() -> isMerged(replica1, "Fantasia"));

        final Bootstrapper bootstrapper = new Bootstrapper(replica1.getBean(GenreRepository.class),
                replica1.getBean(GenreMergeService.class), replica1.getBean(ReaderRepository.class),
                replica1.getBean(ForbiddenNameService.class));
        inTransaction(replica1, () -> {
            bootstrapper.run();
            return null;
        });

        assertEquals(List.of("Fantasy"), interestsOf(replica1, "2024/1"));
    }

    @Test
    void mergeAndNewReaderDoNotBlockEachOther() {
        createGenres("Art", "Travel");
        final GenreRepository genres = replica1.getBean(GenreRepository.class);

        final CompletableFuture<String> reader = inTransaction(replica1, () -> {
            genres.lockByNames(List.of("Art"));
            final CompletableFuture<String> waiting = CompletableFuture
                    .supplyAsync(() -> createReader("order@mail.com", "Travel", "Art"));
            assertThrows(TimeoutException.class, () -> waiting.get(700, TimeUnit.MILLISECONDS));
            genres.lockByNames(List.of("Travel"));
            return waiting;
        });

        assertEquals(List.of("Art", "Travel"), interestsOf(replica1, reader.join()));
    }

    private static void sendMerge(String redundant, String target, long mergedAt) {
        // the contract with lms-books-command, whose exchange is bound to this queue
        replica1.getBean(RabbitTemplate.class).convertAndSend("", "LMS.readers.genre-merges",
                "{\"redundantGenre\":\"" + redundant + "\",\"targetGenre\":\"" + target + "\",\"mergedAt\":" + mergedAt
                        + ",\"mergedBy\":\"books-replica\"}");
    }

    private static String createReader(String username, String... interests) {
        final String number = createPendingReader(username, interests);
        final Long accountId = replica1.getBean(ReaderRepository.class).findByReaderNumber(number).orElseThrow()
                .getPendingAccountId();
        replica1.getBean(ReaderAccountService.class).confirm(accountId);
        return number;
    }

    private static String createPendingReader(String username, String... interests) {
        final CreateReaderRequest request = new CreateReaderRequest();
        request.setUsername(username);
        request.setPassword("Test12345_");
        request.setFullName("Ana Silva");
        request.setBirthDate("2000-01-01");
        request.setPhoneNumber("919191919");
        request.setGdpr(true);
        request.setInterestList(List.of(interests));
        return replica1.getBean(ReaderService.class).create(request, null).getReaderNumber();
    }

    private static List<String> interestsOf(ConfigurableApplicationContext replica, String readerNumber) {
        return inTransaction(replica,
                () -> replica.getBean(ReaderRepository.class).findByReaderNumber(readerNumber).map(
                        reader -> reader.getInterestList().stream().map(Genre::getGenre).sorted().toList())
                        .orElse(null));
    }

    private static boolean isMerged(ConfigurableApplicationContext replica, String genre) {
        return inTransaction(replica, () -> replica.getBean(GenreRepository.class).findByName(genre)
                .map(Genre::isMerged).orElse(false));
    }

    private static String toJson(Object value) {
        try {
            return new ObjectMapper().writeValueAsString(value);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static <T> T inTransaction(ConfigurableApplicationContext replica, Supplier<T> action) {
        return replica.getBean(TransactionTemplate.class).execute(status -> action.get());
    }

    private static void createGenres(String... names) {
        for (ConfigurableApplicationContext replica : List.of(replica1, replica2))
            for (String name : names)
                inTransaction(replica, () -> replica.getBean(GenreRepository.class).save(new Genre(name)));
    }

    private static void await(BooleanSupplier condition) throws InterruptedException {
        for (int i = 0; i < 100 && !condition.getAsBoolean(); i++)
            Thread.sleep(100);
        assertTrue(condition.getAsBoolean(), "The change was not replicated");
    }

    /** Listens to some events of an exchange from now on. */
    private static Supplier<JsonNode> listen(String exchange, String... types) {
        final String queue = "test." + UUID.randomUUID();
        final AmqpAdmin admin = replica1.getBean(AmqpAdmin.class);
        admin.declareQueue(new Queue(queue));
        for (String type : types)
            admin.declareBinding(new Binding(queue, Binding.DestinationType.QUEUE, exchange, type, null));
        return () -> {
            try {
                Message message = null;
                for (int i = 0; i < 30 && message == null; i++) {
                    Thread.sleep(50);
                    message = replica1.getBean(RabbitTemplate.class).receive(queue);
                }
                return message == null ? null : new ObjectMapper().readTree(message.getBody());
            } catch (IOException | InterruptedException e) {
                throw new IllegalStateException(e);
            }
        };
    }
}
