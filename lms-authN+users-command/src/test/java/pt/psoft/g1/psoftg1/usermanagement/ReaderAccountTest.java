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
import pt.psoft.g1.psoftg1.usermanagement.model.Reader;
import pt.psoft.g1.psoftg1.usermanagement.repositories.UserRepository;

import java.io.IOException;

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

    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void listenToTheAnswers() {
        amqpAdmin.declareQueue(new Queue(ANSWERS));
        for (final String type : new String[] { "READER_ACCOUNT_CREATED", "READER_ACCOUNT_REJECTED" }) {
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
