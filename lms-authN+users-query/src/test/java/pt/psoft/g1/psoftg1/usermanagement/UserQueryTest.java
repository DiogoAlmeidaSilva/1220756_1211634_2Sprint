package pt.psoft.g1.psoftg1.usermanagement;

import com.github.fridujo.rabbitmq.mock.compatibility.MockConnectionFactoryFactory;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.AmqpAdmin;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.rabbit.connection.CachingConnectionFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.rabbit.listener.SimpleMessageListenerContainer;
import org.springframework.amqp.rabbit.listener.adapter.MessageListenerAdapter;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import pt.psoft.g1.psoftg1.replication.ReadModelSeeder;
import pt.psoft.g1.psoftg1.shared.model.UserEvents;
import pt.psoft.g1.psoftg1.usermanagement.api.UserViewAMQP;
import pt.psoft.g1.psoftg1.usermanagement.model.UserReadModel;
import pt.psoft.g1.psoftg1.usermanagement.repositories.UserReadRepository;
import pt.psoft.g1.psoftg1.usermanagement.services.UserProjection;

import java.time.LocalDateTime;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({ "test", "bootstrap" })
class UserQueryTest {

    private static final Long ID = 4611686018427387904L;

    @TestConfiguration
    static class InMemoryBroker {
        @Bean
        ConnectionFactory connectionFactory() {
            return new CachingConnectionFactory(MockConnectionFactoryFactory.build());
        }
    }

    @Autowired
    private RabbitTemplate template;
    @Autowired
    private UserReadRepository repository;
    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private UserProjection projection;
    @Autowired
    private ReadModelSeeder seeder;
    @Autowired
    private AmqpAdmin admin;

    @Test
    @WithMockUser(roles = "ADMIN")
    void eventsOfTheCommandSideAreReflectedInTheQueries() throws Exception {
        send(UserEvents.USER_CREATED, "Ana Silva", 0);
        await(user -> user.getFullName().equals("Ana Silva"));
        mockMvc.perform(get("/api/admin/users/" + ID)).andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(ID.toString()))
                .andExpect(jsonPath("$.username").value("ana@mail.com"))
                .andExpect(jsonPath("$.fullName").value("Ana Silva"));

        send(UserEvents.USER_UPDATED, "Ana Costa", 1);
        await(user -> user.getFullName().equals("Ana Costa"));
        mockMvc.perform(post("/api/admin/users/search").contentType(MediaType.APPLICATION_JSON)
                .content("{\"page\":{\"number\":1,\"limit\":10},\"query\":{\"fullName\":\"Costa\"}}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].username").value("ana@mail.com"));

        send(UserEvents.USER_DELETED, "Ana Costa", 2);
        await(user -> !user.isEnabled());
        mockMvc.perform(get("/api/admin/users/" + ID)).andExpect(status().isNotFound());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void bootstrappedUsersExistAndCommandsAreNotAccepted() throws Exception {
        mockMvc.perform(get("/api/admin/users/2")).andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("maria@gmail.com"));
        mockMvc.perform(delete("/api/admin/users/2")).andExpect(status().isMethodNotAllowed());
    }

    @Test
    void tokenIsRequired() throws Exception {
        mockMvc.perform(get("/api/admin/users/2")).andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void oldEventsAreIgnoredAndUpdatesDoNotEnableDeletedUsers() {
        final Long id = 77L;
        projection.apply(user(id, "Rui", false, 3L));
        projection.apply(user(id, "Rui Old", true, 2L));
        assertEquals("Rui", repository.findById(id).orElseThrow().getFullName());

        projection.apply(user(id, "Rui New", false, 4L));
        assertEquals("Rui New", repository.findById(id).orElseThrow().getFullName());
        assertFalse(repository.findById(id).orElseThrow().isEnabled());
    }

    @Test
    void usersThatAlreadyExistInTheCommandSideAreCopied() {
        admin.declareQueue(new Queue(UserEvents.SEED_QUEUE));
        final SimpleMessageListenerContainer commandSide = new SimpleMessageListenerContainer(
                template.getConnectionFactory());
        commandSide.setQueueNames(UserEvents.SEED_QUEUE);
        commandSide.setMessageListener(new MessageListenerAdapter(new Object() {
            @SuppressWarnings("unused")
            public String handleMessage(final String request) {
                final boolean first = request.equals("{\"after\":0}");
                return String.format("{\"replicaId\":\"r\",\"users\":[%s],\"last\":%s}",
                        first ? json(88L, "eva@mail.com", "Eva", true, 2) : json(89L, "ivo@mail.com", "Ivo", false, 1),
                        !first);
            }
        }));
        commandSide.start();
        try {
            seeder.seedLater();
        } finally {
            commandSide.stop();
        }
        assertEquals("Eva", repository.findById(88L).orElseThrow().getFullName());
        assertFalse(repository.findById(89L).orElseThrow().isEnabled());
    }

    private static UserViewAMQP user(final Long id, final String name, final boolean enabled, final Long version) {
        return new UserViewAMQP(id, "rui@mail.com", name, LocalDateTime.now(), enabled, version, 1L, "r");
    }

    private void send(final String event, final String name, final int version) {
        template.convertAndSend("LMS.users", event,
                json(ID, "ana@mail.com", name, !UserEvents.USER_DELETED.equals(event), version));
    }

    // same format as the UserViewAMQP of lms-authN+users-command
    private static String json(final Long id, final String username, final String name, final boolean enabled,
            final int version) {
        return String.format("""
                {"id":%d,"username":"%s","passwordHash":"hash","name":"%s","type":"READER",
                 "authorities":["READER"],"createdAt":"2026-12-29T20:30:15.1234567","enabled":%s,"version":%d,
                 "changedAt":1,"changedBy":"r"}""", id, username, name, enabled, version);
    }

    private void await(final Predicate<UserReadModel> condition) throws InterruptedException {
        for (int i = 0; i < 100 && repository.findById(ID).filter(condition).isEmpty(); i++) {
            Thread.sleep(100);
        }
        assertTrue(repository.findById(ID).filter(condition).isPresent(), "The event was not handled");
    }
}
