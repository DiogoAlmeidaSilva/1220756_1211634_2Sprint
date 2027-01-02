package pt.psoft.g1.psoftg1.usermanagement;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.fridujo.rabbitmq.mock.compatibility.MockConnectionFactoryFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.AmqpAdmin;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.rabbit.connection.CachingConnectionFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import pt.psoft.g1.psoftg1.usermanagement.model.Librarian;
import pt.psoft.g1.psoftg1.usermanagement.model.Reader;
import pt.psoft.g1.psoftg1.usermanagement.model.User;
import pt.psoft.g1.psoftg1.usermanagement.repositories.UserRepository;
import pt.psoft.g1.psoftg1.usermanagement.services.UpdateUserCommand;
import pt.psoft.g1.psoftg1.usermanagement.services.UserCommandService;

import java.io.IOException;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Accounts requested by lms-reader-command, with an in-memory RabbitMQ.
 */
@SpringBootTest(properties = { "spring.datasource.url=jdbc:h2:mem:readeraccounts", "lms.replication.enabled=true",
        "lms.outbox.delay-ms=50" })
@AutoConfigureMockMvc
class ReaderAccountTest {
    private static final String PASSWORD = "Test12345_";
    private static final String ANSWERS = "test.answers";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private RabbitTemplate rabbitTemplate;
    @Autowired
    private AmqpAdmin amqpAdmin;
    @Autowired
    private UserRepository users;
    @Autowired
    private UserCommandService userCommandService;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void listenToTheAnswers() {
        amqpAdmin.declareQueue(new Queue(ANSWERS));
        for (final String type : new String[] { "READER_ACCOUNT_CREATED", "READER_ACCOUNT_REJECTED",
                "READER_ACCOUNT_DISABLED" }) {
            amqpAdmin.declareBinding(new Binding(ANSWERS, Binding.DestinationType.QUEUE, "LMS.users", type, null));
        }
    }

    @Test
    void requestedReaderCanLogin() throws Exception {
        request(101L, "ana@mail.com", "Ana Silva");
        assertAnswer("READER_ACCOUNT_CREATED", 101L);

        assertInstanceOf(Reader.class, users.findById(101L).orElseThrow());
        mockMvc.perform(post("/api/public/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"ana@mail.com\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isOk());

        // a repeated request is answered again, without changing the account
        request(101L, "ana@mail.com", "Ana Silva");
        assertAnswer("READER_ACCOUNT_CREATED", 101L);
        assertEquals(0L, users.findById(101L).orElseThrow().getVersion());
    }

    @Test
    void invalidRequestsAreRejected() throws Exception {
        request(201L, "rui@mail.com", "Rui Costa");
        assertAnswer("READER_ACCOUNT_CREATED", 201L);

        request(202L, "rui@mail.com", "Another Rui");
        assertAnswer("READER_ACCOUNT_REJECTED", 202L);
        request(203L, "not an email", "Rui Costa");
        assertAnswer("READER_ACCOUNT_REJECTED", 203L);

        assertEquals(201L, users.findByUsername("rui@mail.com").orElseThrow().getId());
        assertTrue(users.findById(202L).isEmpty());
        assertTrue(users.findById(203L).isEmpty());
    }

    @Test
    void closedReaderCannotLogin() throws Exception {
        request(301L, "lia@mail.com", "Lia Reis");
        assertAnswer("READER_ACCOUNT_CREATED", 301L);

        disable("closure-1", 301L, "lia@mail.com");
        assertDisabled("closure-1");
        mockMvc.perform(post("/api/public/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"lia@mail.com\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isUnauthorized());
        final Long version = users.findById(301L).orElseThrow().getVersion();

        // a repeated request is answered again, without changing the account
        disable("closure-1", 301L, "lia@mail.com");
        assertDisabled("closure-1");
        assertEquals(version, users.findById(301L).orElseThrow().getVersion());

        // there is nothing to disable, and it must not stop the closure
        disable("closure-2", null, "nobody@mail.com");
        assertDisabled("closure-2");
    }

    @Test
    void renamedAccountIsDisabledInsteadOfTheOneThatHasItsOldUsername() throws Exception {
        request(401L, "old@mail.com", "Eva Reis");
        assertAnswer("READER_ACCOUNT_CREATED", 401L);
        userCommandService.update(new UpdateUserCommand(401L, null, "new@mail.com", null, Set.of("READER")));
        request(402L, "old@mail.com", "Another Reader");
        assertAnswer("READER_ACCOUNT_CREATED", 402L);

        disable("closure-4", 401L, "old@mail.com");
        assertDisabled("closure-4");
        assertFalse(users.findById(401L).orElseThrow().isEnabled());
        assertTrue(users.findById(402L).orElseThrow().isEnabled());
    }

    @Test
    void accountThatDidNotArriveYetIsNotAnsweredAsDisabled() throws Exception {
        disable("closure-5", 501L, "late@mail.com");
        assertNull(rabbitTemplate.receive(ANSWERS, 2_000));

        request(501L, "late@mail.com", "Late Reader");
        assertAnswer("READER_ACCOUNT_CREATED", 501L);
        disable("closure-5", 501L, "late@mail.com");
        assertDisabled("closure-5");
        assertFalse(users.findById(501L).orElseThrow().isEnabled());
    }

    @Test
    void accountOfALibrarianIsNotDisabled() throws Exception {
        final User librarian = users.save(Librarian.newLibrarian("maria@mail.com", PASSWORD, "Maria Reis"));
        disable("closure-3", null, "maria@mail.com");
        assertDisabled("closure-3");
        assertTrue(users.findById(librarian.getId()).orElseThrow().isEnabled());
    }

    @Test
    void unreadableRequestGoesToTheDeadLetterQueue() {
        rabbitTemplate.convertAndSend("LMS.readers", "READER_ACCOUNT_REQUESTED", "{\"username\":\"x@mail.com\"}");
        assertNotNull(rabbitTemplate.receive("LMS.users.reader-accounts.dlq", 10_000));
    }

    private void request(final long userId, final String username, final String name) throws IOException {
        rabbitTemplate.convertAndSend("LMS.readers", "READER_ACCOUNT_REQUESTED",
                objectMapper.writeValueAsString(objectMapper.createObjectNode().put("userId", userId)
                        .put("username", username).put("passwordHash", new BCryptPasswordEncoder().encode(PASSWORD))
                        .put("name", name)));
    }

    private void disable(final String closureId, final Long accountId, final String username) {
        rabbitTemplate.convertAndSend("LMS.readers", "READER_ACCOUNT_DISABLE_REQUESTED",
                "{\"closureId\":\"" + closureId + "\",\"accountId\":" + accountId + ",\"username\":\"" + username + "\"}");
    }

    private void assertDisabled(final String closureId) throws IOException {
        final Message message = rabbitTemplate.receive(ANSWERS, 10_000);
        assertNotNull(message, "The request was not answered");
        assertEquals("READER_ACCOUNT_DISABLED", message.getMessageProperties().getReceivedRoutingKey());
        assertEquals(closureId, objectMapper.readTree(message.getBody()).get("closureId").asText());
    }

    private void assertAnswer(final String type, final long userId) throws IOException {
        final Message message = rabbitTemplate.receive(ANSWERS, 10_000);
        assertNotNull(message, "The request was not answered");
        assertEquals(type, message.getMessageProperties().getReceivedRoutingKey());
        final JsonNode answer = objectMapper.readTree(message.getBody());
        assertEquals(userId, answer.get("userId").asLong());
    }

    @TestConfiguration
    static class InMemoryBroker {
        @Bean
        ConnectionFactory connectionFactory() {
            final CachingConnectionFactory factory = new CachingConnectionFactory(MockConnectionFactoryFactory.build());
            factory.setPublisherConfirmType(CachingConnectionFactory.ConfirmType.SIMPLE);
            return factory;
        }
    }
}
