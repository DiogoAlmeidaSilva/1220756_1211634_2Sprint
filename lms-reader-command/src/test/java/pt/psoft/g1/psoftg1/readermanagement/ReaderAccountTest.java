package pt.psoft.g1.psoftg1.readermanagement;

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
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import pt.psoft.g1.psoftg1.readermanagement.repositories.ReaderRepository;
import pt.psoft.g1.psoftg1.replication.seed.SeedPageReader;
import pt.psoft.g1.psoftg1.replication.seed.SeedRequest;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.BooleanSupplier;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Registration of a reader, with an in-memory RabbitMQ where the test plays the part of lms-authN+users-command.
 */
@SpringBootTest(properties = { "spring.datasource.url=jdbc:h2:mem:readeraccounts", "spring.sql.init.mode=never",
        "spring.jpa.hibernate.ddl-auto=create-drop", "file.upload-dir=target/test-uploads", "lms.outbox.delay=50ms" })
@AutoConfigureMockMvc
class ReaderAccountTest {
    private static final String PASSWORD = "Test12345_";
    private static final String CREATED_EVENTS = "test.reader-created";
    private static final Path UPLOADS = Path.of("target/test-uploads");

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private RabbitTemplate rabbitTemplate;
    @Autowired
    private AmqpAdmin amqpAdmin;
    @Autowired
    private ReaderRepository readers;
    @Autowired
    private SeedPageReader seed;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void listenToTheCreatedReaders() {
        amqpAdmin.declareQueue(new Queue(CREATED_EVENTS));
        amqpAdmin.declareBinding(new Binding(CREATED_EVENTS, Binding.DestinationType.QUEUE, "LMS.readers",
                "READER_CREATED", null));
    }

    @Test
    void readerIsOnlyPublishedAfterTheAccountIsCreated() throws Exception {
        register("ana@mail.com").andExpect(status().isCreated());

        final JsonNode request = receive("LMS.users.reader-accounts");
        assertEquals("ana@mail.com", request.get("username").asText());
        assertEquals("Ana Silva", request.get("name").asText());
        assertFalse(request.toString().contains(PASSWORD));
        assertTrue(new BCryptPasswordEncoder().matches(PASSWORD, request.get("passwordHash").asText()));

        assertTrue(readers.findByUsernameWithAccount("ana@mail.com").isEmpty());
        assertTrue(seed.read(new SeedRequest("")).readers().stream()
                .noneMatch(reader -> reader.getUsername().equals("ana@mail.com")));
        assertNull(rabbitTemplate.receive(CREATED_EVENTS, 500));
        register("ana@mail.com").andExpect(status().isConflict());

        answer("READER_ACCOUNT_CREATED", request.get("userId").asLong(), null);

        assertEquals("ana@mail.com", receive(CREATED_EVENTS).get("username").asText());
        assertTrue(readers.findByUsernameWithAccount("ana@mail.com").isPresent());

        answer("READER_ACCOUNT_CREATED", request.get("userId").asLong(), null);
        assertNull(rabbitTemplate.receive(CREATED_EVENTS, 500), "repeated answer");
    }

    @Test
    void readerIsRemovedWhenTheAccountIsRejected() throws Exception {
        final long filesBefore = countFiles();
        register("rui@mail.com").andExpect(status().isCreated());
        assertEquals(filesBefore + 1, countFiles());
        final long userId = receive("LMS.users.reader-accounts").get("userId").asLong();

        answer("READER_ACCOUNT_REJECTED", userId + 1, "another reader");
        answer("READER_ACCOUNT_REJECTED", userId, "Username already exists!");

        await(() -> readers.findByUsername("rui@mail.com").isEmpty());
        await(() -> countFiles() == filesBefore);
        assertNull(rabbitTemplate.receive(CREATED_EVENTS, 500));

        // the username can be used again
        register("rui@mail.com").andExpect(status().isCreated());
        receive("LMS.users.reader-accounts");
    }

    private ResultActions register(String username) throws Exception {
        return mockMvc.perform(multipart("/api/readers")
                .file(new MockMultipartFile("photo", "photo.png", "image/png", new byte[] { 1, 2, 3 }))
                .param("username", username).param("password", PASSWORD).param("fullName", "Ana Silva")
                .param("birthDate", "2000-01-01").param("phoneNumber", "919191919").param("gdpr", "true"));
    }

    private JsonNode receive(String queue) throws IOException {
        final Message message = rabbitTemplate.receive(queue, 10_000);
        assertNotNull(message, "Nothing was sent to " + queue);
        return objectMapper.readTree(message.getBody());
    }

    private void answer(String type, long userId, String reason) throws IOException {
        rabbitTemplate.convertAndSend("LMS.users", type, objectMapper
                .writeValueAsString(objectMapper.createObjectNode().put("userId", userId).put("reason", reason)));
    }

    private static long countFiles() {
        if (!Files.exists(UPLOADS))
            return 0;
        try (Stream<Path> files = Files.list(UPLOADS)) {
            return files.count();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void await(BooleanSupplier condition) throws InterruptedException {
        for (int i = 0; i < 100 && !condition.getAsBoolean(); i++)
            Thread.sleep(100);
        assertTrue(condition.getAsBoolean(), "The answer was not handled");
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
