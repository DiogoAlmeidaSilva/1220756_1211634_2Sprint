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
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.DefaultMockMvcBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import pt.psoft.g1.psoftg1.LMSBooks;
import pt.psoft.g1.psoftg1.authormanagement.model.Author;
import pt.psoft.g1.psoftg1.authormanagement.repositories.AuthorRepository;
import pt.psoft.g1.psoftg1.bookmanagement.api.BookViewAMQP;
import pt.psoft.g1.psoftg1.bookmanagement.model.Book;
import pt.psoft.g1.psoftg1.bookmanagement.publishers.BookEventsPublisher;
import pt.psoft.g1.psoftg1.bookmanagement.repositories.BookRepository;
import pt.psoft.g1.psoftg1.genremanagement.api.GenreMergedAMQP;
import pt.psoft.g1.psoftg1.genremanagement.model.Genre;
import pt.psoft.g1.psoftg1.genremanagement.repositories.GenreRepository;
import pt.psoft.g1.psoftg1.genremanagement.services.GenreMergeService;
import pt.psoft.g1.psoftg1.replication.CatalogEventFactory;
import pt.psoft.g1.psoftg1.replication.CatalogReplicationService;

import java.io.IOException;
import java.util.List;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Two replicas, each with its own database, connected by an in-memory RabbitMQ.
 */
class GenreMergeTest {
    private static final com.rabbitmq.client.ConnectionFactory BROKER = MockConnectionFactoryFactory.build();

    private static ConfigurableApplicationContext replica1;
    private static ConfigurableApplicationContext replica2;

    @BeforeAll
    static void startReplicas() {
        replica1 = start("genres_1");
        replica2 = start("genres_2");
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
        return new SpringApplicationBuilder(LMSBooks.class).initializers(mockBroker).run("--server.port=0",
                "--spring.datasource.url=jdbc:h2:mem:" + database, "--spring.jmx.enabled=false",
                "--lms.outbox.delay-ms=50", "--spring.profiles.active=two-replicas");
    }

    @Test
    void mergeMovesTheBooksInEveryReplica() throws Exception {
        createGenres("Sci-Fi", "Science Fiction");
        createBook("9789720706386", "Sci-Fi");
        createBook("9789723716160", "Science Fiction");
        final Supplier<JsonNode> bookEvents = listen("LMS.books", "BOOK_UPDATED", "GENRE_MERGED");

        merge("LIBRARIAN", "Sci-Fi", "Science Fiction").andExpect(status().isOk())
                .andExpect(jsonPath("$.updatedBooks").value(1));

        assertEquals("Science Fiction", genreOf(replica1, "9789720706386"));
        await(() -> isMerged(replica2, "Sci-Fi"));
        assertEquals("Science Fiction", genreOf(replica2, "9789720706386"));

        // lms-books-query and lms-lending only need the event of the book, and it is sent only once
        final JsonNode book = bookEvents.get();
        assertEquals("9789720706386", book.get("isbn").asText());
        assertEquals("Science Fiction", book.get("genre").asText());
        assertEquals(1, book.get("version").asLong());
        assertEquals("Sci-Fi", bookEvents.get().get("redundantGenre").asText());
        assertNull(bookEvents.get());

        // the merge waits for lms-reader-command, which is not running
        final Message forReaders = replica1.getBean(RabbitTemplate.class).receive("LMS.readers.genre-merges", 5000);
        assertNotNull(forReaders);

        merge("LIBRARIAN", "Sci-Fi", "Science Fiction").andExpect(status().isOk())
                .andExpect(jsonPath("$.updatedBooks").value(0));
        merge("LIBRARIAN", "Science Fiction", "Sci-Fi").andExpect(status().isNotFound());

        // a new replica also learns about the merge
        try (ConfigurableApplicationContext replica3 = start("genres_3")) {
            assertTrue(isMerged(replica3, "Sci-Fi"));
            assertEquals("Science Fiction", genreOf(replica3, "9789720706386"));
        }
    }

    @Test
    void invalidMergesAreRejected() throws Exception {
        createGenres("Poetry", "Drama");
        merge("READER", "Poetry", "Drama").andExpect(status().isForbidden());
        merge("LIBRARIAN", "Poetry", "Unknown").andExpect(status().isNotFound());
        merge("LIBRARIAN", "Unknown", "Drama").andExpect(status().isNotFound());
        merge("LIBRARIAN", "Poetry", "Poetry").andExpect(status().isBadRequest());
        merge("LIBRARIAN", "Poetry", " ").andExpect(status().isBadRequest());
        assertFalse(isMerged(replica1, "Poetry"));
    }

    @Test
    void booksCreatedInAnotherReplicaDuringTheMergeAreAlsoMoved() throws Exception {
        createGenres("Crime", "Mystery");
        final GenreMergeService merges1 = replica1.getBean(GenreMergeService.class);
        merges1.merge("Crime", "Mystery");
        await(() -> isMerged(replica2, "Crime"));

        // as sent by a replica that did not know the merge yet
        assertEquals("Mystery", merges1.findOrCreate("Crime").getGenre());

        // and when that replica receives the merge, it moves its own book
        createGenres("Horror");
        createBook("9789895612864", "Horror");
        final Supplier<JsonNode> bookEvents = listen("LMS.books", "BOOK_UPDATED");
        assertTrue(merges1.apply(new GenreMergedAMQP("Horror", "Crime", 1L, "other")));
        assertEquals("Mystery", genreOf(replica1, "9789895612864"));
        assertEquals("Mystery", bookEvents.get().get("genre").asText());
        await(() -> genreOf(replica2, "9789895612864").equals("Mystery"));
    }

    @Test
    void oldestOfTwoOppositeMergesIsKept() throws Exception {
        createGenres("Kids", "Children");
        createBook("9782722203402", "Kids");
        final GenreMergeService merges2 = replica2.getBean(GenreMergeService.class);
        final GenreMergedAMQP oldest = new GenreMergedAMQP("Children", "Kids", 1L, "a");
        final GenreMergedAMQP newest = new GenreMergedAMQP("Kids", "Children", 2L, "b");

        assertTrue(merges2.apply(newest));
        assertEquals("Children", genreOf(replica2, "9782722203402"));
        assertTrue(merges2.apply(oldest));
        assertEquals("Kids", genreOf(replica2, "9782722203402"));
        assertFalse(merges2.apply(newest));
        assertFalse(merges2.apply(oldest));

        // the other replica receives them in the opposite order
        final GenreMergeService merges1 = replica1.getBean(GenreMergeService.class);
        assertTrue(merges1.apply(oldest));
        assertFalse(merges1.apply(newest));
        await(() -> genreOf(replica1, "9782722203402").equals("Kids"));
        for (ConfigurableApplicationContext replica : List.of(replica1, replica2)) {
            assertTrue(isMerged(replica, "Children"));
            assertFalse(isMerged(replica, "Kids"));
        }
    }

    @Test
    void mergeKeepsAnEditThatIsStillOnItsWay() throws Exception {
        createGenres("Thrillers", "Suspense");
        createBook("9782826012092", "Thrillers");
        final BookViewAMQP edit = inTransaction(replica2, () -> replica2.getBean(CatalogEventFactory.class)
                .toEvent(replica2.getBean(BookRepository.class).findByIsbn("9782826012092").orElseThrow()));
        edit.setTitle("New title");
        edit.setVersion(1L);
        edit.setModifiedAt(1000L);
        edit.setModifiedBy("replica2");
        assertTrue(replica2.getBean(CatalogReplicationService.class).apply(edit));

        replica1.getBean(GenreMergeService.class).merge("Thrillers", "Suspense");
        await(() -> isMerged(replica2, "Thrillers"));
        replica1.getBean(CatalogReplicationService.class).apply(edit);

        for (ConfigurableApplicationContext replica : List.of(replica1, replica2))
            await(() -> inTransaction(replica, () -> {
                final Book book = replica.getBean(BookRepository.class).findByIsbn("9782826012092").orElseThrow();
                return "New title".equals(book.getTitle().toString()) && "Suspense".equals(book.getGenre().getGenre())
                        && book.getVersion() == 2;
            }));
    }

    private static ResultActions merge(String role, String redundant, String target) throws Exception {
        final DefaultMockMvcBuilder builder = MockMvcBuilders
                .webAppContextSetup((WebApplicationContext) replica1).apply(springSecurity());
        final MockMvc mockMvc = builder.build();
        return mockMvc.perform(post("/api/genres/merge")
                .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_" + role)))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"redundantGenre\":\"" + redundant + "\",\"targetGenre\":\"" + target + "\"}"));
    }

    private static void createBook(String isbn, String genre) throws InterruptedException {
        final AuthorRepository authors = replica1.getBean(AuthorRepository.class);
        final BookRepository books = replica1.getBean(BookRepository.class);
        inTransaction(replica1, () -> {
            final Author author = authors.findByAuthorNumber(1L)
                    .orElseGet(() -> authors.save(Author.withNumber(1, "Ana Silva", "Bio", null)));
            final Book book = books.save(new Book(isbn, "Title", "Description",
                    replica1.getBean(GenreRepository.class).findByString(genre).orElseThrow(), List.of(author), null));
            return replica1.getBean(BookEventsPublisher.class).sendBookCreated(book);
        });
        inTransaction(replica2, () -> {
            final AuthorRepository authors2 = replica2.getBean(AuthorRepository.class);
            return authors2.findByAuthorNumber(1L)
                    .orElseGet(() -> authors2.save(Author.withNumber(1, "Ana Silva", "Bio", null)));
        });
        await(() -> genreOf(replica2, isbn) != null);
    }

    private static String genreOf(ConfigurableApplicationContext replica, String isbn) {
        return inTransaction(replica, () -> replica.getBean(BookRepository.class).findByIsbn(isbn)
                .map(book -> book.getGenre().getGenre()).orElse(null));
    }

    private static boolean isMerged(ConfigurableApplicationContext replica, String genre) {
        return inTransaction(replica,
                () -> replica.getBean(GenreRepository.class).findByName(genre).orElseThrow().isMerged());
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
