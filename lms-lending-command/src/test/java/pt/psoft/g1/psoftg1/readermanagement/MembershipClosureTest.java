package pt.psoft.g1.psoftg1.readermanagement;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.fridujo.rabbitmq.mock.compatibility.MockConnectionFactoryFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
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
import pt.psoft.g1.psoftg1.LMSLendingCommand;
import pt.psoft.g1.psoftg1.bookmanagement.api.BookViewAMQP;
import pt.psoft.g1.psoftg1.exceptions.LendingForbiddenException;
import pt.psoft.g1.psoftg1.lendingmanagement.model.Lending;
import pt.psoft.g1.psoftg1.lendingmanagement.repositories.LendingRepository;
import pt.psoft.g1.psoftg1.lendingmanagement.services.CreateLendingCommand;
import pt.psoft.g1.psoftg1.lendingmanagement.services.LendingCommandService;
import pt.psoft.g1.psoftg1.lendingmanagement.services.ReturnLendingCommand;
import pt.psoft.g1.psoftg1.readermanagement.api.MembershipAMQP;
import pt.psoft.g1.psoftg1.readermanagement.api.ReaderViewAMQP;
import pt.psoft.g1.psoftg1.readermanagement.model.ReaderDetails;
import pt.psoft.g1.psoftg1.readermanagement.repositories.ReaderRepository;
import pt.psoft.g1.psoftg1.replication.LendingReplicationService;

import java.io.IOException;
import java.util.List;
import java.util.UUID;
import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Two replicas, each with its own database, connected by an in-memory RabbitMQ where the test plays the part of
 * lms-reader-command.
 */
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class MembershipClosureTest {
    private static final String ISBN = "9789720706386";
    private static final String ANSWERS = "test.closure-answers";
    private static final com.rabbitmq.client.ConnectionFactory BROKER = MockConnectionFactoryFactory.build();

    private static ConfigurableApplicationContext replica1;
    private static ConfigurableApplicationContext replica2;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeAll
    static void startReplicas() {
        replica1 = start("closures_1");
        replica2 = start("closures_2");
        final AmqpAdmin admin = replica1.getBean(AmqpAdmin.class);
        admin.declareQueue(new Queue(ANSWERS));
        for (String type : List.of("MEMBERSHIP_CLOSURE_APPROVED", "MEMBERSHIP_CLOSURE_REFUSED"))
            admin.declareBinding(new Binding(ANSWERS, Binding.DestinationType.QUEUE, "LMS.lendings", type, null));
    }

    @AfterAll
    static void stopReplicas() {
        replica2.close();
        replica1.close();
    }

    private static ConfigurableApplicationContext start(String database) {
        final ApplicationContextInitializer<GenericApplicationContext> mockBroker = context -> context
                .registerBean(ConnectionFactory.class, () -> {
                    final CachingConnectionFactory factory = new CachingConnectionFactory(BROKER);
                    factory.setPublisherConfirmType(CachingConnectionFactory.ConfirmType.SIMPLE);
                    return factory;
                });
        final ConfigurableApplicationContext replica = new SpringApplicationBuilder(LMSLendingCommand.class)
                .initializers(mockBroker).run("--server.port=0", "--spring.profiles.active=replicas",
                        "--spring.datasource.url=jdbc:h2:mem:" + database, "--spring.jmx.enabled=false",
                        "--spring.task.scheduling.pool.size=3", "--lms.outbox.delay-ms=300",
                        "--lms.membership.verification-delay-ms=2000", "--lms.membership.check-ms=100");
        replica.getBean(LendingReplicationService.class).apply(book());
        return replica;
    }

    private static BookViewAMQP book() {
        final BookViewAMQP book = new BookViewAMQP();
        book.setIsbn(ISBN);
        book.setTitle("Title");
        book.setVersion(0L);
        return book;
    }

    @Test
    void readerWithoutActiveLendingsIsBlockedAndKeepsTheHistory() throws Exception {
        final String reader = createReader("2026/1");
        final Lending lending = lend(replica1, reader);
        replica1.getBean(LendingCommandService.class).returnLending(new ReturnLendingCommand(
                lending.getLendingNumber(), reader + "@mail.com", null, lending.getVersion()));
        await(() -> !isActive(replica2, lending.getLendingNumber()));

        final String closureId = requestClosure(reader);

        await(() -> !canBorrow(replica1, reader) || !canBorrow(replica2, reader));
        assertAnswer("MEMBERSHIP_CLOSURE_APPROVED", closureId);

        sendReader(reader, "CLOSED", 2);
        for (ConfigurableApplicationContext replica : List.of(replica1, replica2)) {
            await(() -> !canBorrow(replica, reader));
            assertThrows(LendingForbiddenException.class, () -> lend(replica, reader));
            assertTrue(replica.getBean(LendingRepository.class).findByLendingNumber(lending.getLendingNumber())
                    .isPresent());
        }
    }

    // the last one, because closing a connection to the in-memory broker stops the queues of the others
    @Test
    @Order(Integer.MAX_VALUE)
    void newReplicaKnowsTheClosedMemberships() throws Exception {
        final String reader = createReader("2026/6");
        sendReader(reader, "CLOSED", 2);
        await(() -> !canBorrow(replica1, reader) && !canBorrow(replica2, reader));

        try (ConfigurableApplicationContext replica3 = start("closures_3")) {
            assertFalse(canBorrow(replica3, reader));
        }
    }

    @Test
    void readerWithAnActiveLendingIsRefusedAndCanBorrowAgain() throws Exception {
        final String reader = createReader("2026/2");
        final Lending lending = lend(replica1, reader);
        await(() -> isActive(replica2, lending.getLendingNumber()));

        assertAnswer("MEMBERSHIP_CLOSURE_REFUSED", requestClosure(reader));

        sendReader(reader, "ACTIVE", 2);
        await(() -> canBorrow(replica1, reader) && canBorrow(replica2, reader));
        // a late event does not block the reader again
        sendReader(reader, "CLOSING", 1);
        sendReader("2026/99", "ACTIVE", 0);
        await(() -> knows(replica1, "2026/99") && knows(replica2, "2026/99"));
        assertTrue(canBorrow(replica1, reader) && canBorrow(replica2, reader));
    }

    @Test
    void lendingMadeInAnyReplicaJustBeforeTheRequestIsFound() throws Exception {
        final String first = createReader("2026/3");
        final String second = createReader("2026/4");

        // each in a different replica, and one of them is not the one that verifies the lendings
        lend(replica1, first);
        final String firstClosure = requestClosure(first);
        assertAnswer("MEMBERSHIP_CLOSURE_REFUSED", firstClosure);
        lend(replica2, second);
        final String secondClosure = requestClosure(second);
        assertAnswer("MEMBERSHIP_CLOSURE_REFUSED", secondClosure);
    }

    @Test
    void unknownReaderIsAlsoBlockedAndInvalidRequestsAreDiscarded() throws Exception {
        broker().convertAndSend("LMS.readers", "MEMBERSHIP_CLOSURE_REQUESTED", "{\"readerNumber\":\"2026/5\"}");
        assertNotNull(broker().receive("LMS.lendings.membership-closures.dlq", 10_000));

        assertAnswer("MEMBERSHIP_CLOSURE_APPROVED", requestClosure("2026/5"));
        assertTrue(!canBorrow(replica1, "2026/5") || !canBorrow(replica2, "2026/5"));
    }

    private String createReader(String number) throws Exception {
        sendReader(number, "ACTIVE", 0);
        await(() -> knows(replica1, number) && knows(replica2, number));
        return number;
    }

    private void sendReader(String number, String status, long membershipVersion) throws IOException {
        final ReaderViewAMQP reader = new ReaderViewAMQP(number, number + "@mail.com", 0L, 1L, "reader-replica",
                new MembershipAMQP(status, membershipVersion, 1L, "r"));
        broker().convertAndSend("LMS.readers", "READER_UPDATED", objectMapper.writeValueAsString(reader));
    }

    private String requestClosure(String number) {
        final String closureId = UUID.randomUUID().toString();
        broker().convertAndSend("LMS.readers", "MEMBERSHIP_CLOSURE_REQUESTED",
                "{\"closureId\":\"" + closureId + "\",\"readerNumber\":\"" + number + "\",\"username\":\"" + number
                        + "@mail.com\",\"membership\":{\"status\":\"CLOSING\",\"closureRefusal\":null,\"version\":1,"
                        + "\"modifiedAt\":1,\"modifiedBy\":\"r\"}}");
        return closureId;
    }

    private void assertAnswer(String type, String closureId) throws IOException {
        final Message message = broker().receive(ANSWERS, 15_000);
        assertNotNull(message, "The request was not answered");
        final JsonNode answer = objectMapper.readTree(message.getBody());
        assertEquals(closureId, answer.get("closureId").asText());
        assertEquals(type, message.getMessageProperties().getReceivedRoutingKey());
    }

    private static RabbitTemplate broker() {
        return replica1.getBean(RabbitTemplate.class);
    }

    private static Lending lend(ConfigurableApplicationContext replica, String reader) {
        return replica.getBean(LendingCommandService.class).create(new CreateLendingCommand(ISBN, reader));
    }

    private static boolean isActive(ConfigurableApplicationContext replica, String lendingNumber) {
        return replica.getBean(LendingRepository.class).findByLendingNumber(lendingNumber)
                .map(lending -> lending.getReturnedDate() == null).orElse(true);
    }

    private static boolean knows(ConfigurableApplicationContext replica, String reader) {
        return replica.getBean(ReaderRepository.class).findByReaderNumber(reader).isPresent();
    }

    private static boolean canBorrow(ConfigurableApplicationContext replica, String reader) {
        return replica.getBean(ReaderRepository.class).findByReaderNumber(reader)
                .map(ReaderDetails::hasActiveMembership).orElse(true);
    }

    private static void await(BooleanSupplier condition) throws InterruptedException {
        for (int i = 0; i < 150 && !condition.getAsBoolean(); i++)
            Thread.sleep(100);
        assertTrue(condition.getAsBoolean(), "The condition was not met");
    }
}
