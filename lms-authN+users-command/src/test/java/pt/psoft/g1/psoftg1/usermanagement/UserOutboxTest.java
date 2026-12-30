package pt.psoft.g1.psoftg1.usermanagement;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.connection.CachingConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import pt.psoft.g1.psoftg1.outbox.OutboxEvent;
import pt.psoft.g1.psoftg1.outbox.OutboxRelay;
import pt.psoft.g1.psoftg1.outbox.OutboxRepository;
import pt.psoft.g1.psoftg1.shared.model.UserEvents;
import pt.psoft.g1.psoftg1.usermanagement.api.UserViewAMQP;
import pt.psoft.g1.psoftg1.usermanagement.model.Role;
import pt.psoft.g1.psoftg1.usermanagement.model.User;
import pt.psoft.g1.psoftg1.usermanagement.repositories.UserRepository;
import pt.psoft.g1.psoftg1.usermanagement.services.CreateUserCommand;
import pt.psoft.g1.psoftg1.usermanagement.services.DeleteUserCommand;
import pt.psoft.g1.psoftg1.usermanagement.services.UpdateUserCommand;
import pt.psoft.g1.psoftg1.usermanagement.services.UserCommandService;
import pt.psoft.g1.psoftg1.usermanagement.services.UserReplicationService;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:outboxdb")
@Transactional
class UserOutboxTest {

    @Autowired
    private UserCommandService commands;
    @Autowired
    private UserReplicationService replication;
    @Autowired
    private UserRepository users;
    @Autowired
    private OutboxRepository outbox;

    private User ana;

    @BeforeEach
    void createAna() {
        ana = commands.create(new CreateUserCommand("ana@mail.com", "Test12345_", "Ana", Role.READER));
    }

    @Test
    void eachCommandStoresAnEvent() {
        commands.update(new UpdateUserCommand(ana.getId(), "Ana Costa", null, null, null));
        commands.delete(new DeleteUserCommand(ana.getId()));

        final List<OutboxEvent> events = outbox.findTop50ByOrderById();
        assertEquals(List.of(UserEvents.USER_CREATED, UserEvents.USER_UPDATED, UserEvents.USER_DELETED),
                events.stream().map(OutboxEvent::getType).toList());
        assertTrue(events.get(1).getPayload().contains("\"name\":\"Ana Costa\""));
        assertTrue(events.get(1).getPayload().contains("\"version\":1"));
        assertTrue(events.get(2).getPayload().contains("\"enabled\":false"));
    }

    @Test
    void eventsAreKeptWhenTheBrokerIsNotAvailable() {
        final CachingConnectionFactory noBroker = new CachingConnectionFactory("localhost", 1);
        final OutboxRelay relay = new OutboxRelay(outbox, new RabbitTemplate(noBroker));

        assertThrows(AmqpException.class, relay::sendPending);
        assertEquals(1, outbox.count());
        noBroker.destroy();
    }

    @Test
    void onlyNewerStatesAreApplied() {
        final UserViewAMQP old = UserViewAMQP.from(ana);
        assertFalse(replication.apply(old), "own event");

        final UserViewAMQP disabled = state(ana.getId(), "Ana Costa", false, 5L, ana.getCreatedAt());
        assertTrue(replication.apply(disabled));
        assertFalse(replication.apply(disabled), "repeated event");
        assertFalse(replication.apply(old), "event out of order");

        final User stored = users.findById(ana.getId()).orElseThrow();
        assertEquals("Ana Costa", stored.getName().toString());
        assertEquals(5L, stored.getVersion());
        assertFalse(stored.isEnabled());
    }

    @Test
    void oldestAccountKeepsTheUsername() {
        final LocalDateTime createdAt = ana.getCreatedAt();
        assertFalse(replication.apply(state(10L, "Newer Ana", true, 0L, createdAt.plusSeconds(1))));
        assertEquals(ana.getId(), users.findByUsername("ana@mail.com").orElseThrow().getId());

        assertTrue(replication.apply(state(11L, "Older Ana", true, 0L, createdAt.minusSeconds(1))));
        assertEquals(11L, users.findByUsername("ana@mail.com").orElseThrow().getId());
        assertTrue(users.findById(ana.getId()).isEmpty());
        assertEquals(createdAt.minusSeconds(1).withNano(0),
                users.findById(11L).orElseThrow().getCreatedAt().withNano(0));
    }

    private static UserViewAMQP state(final Long id, final String name, final boolean enabled, final Long version,
            final LocalDateTime createdAt) {
        return new UserViewAMQP(id, "ana@mail.com", "hash", name, Role.READER, Set.of(Role.READER), createdAt, enabled,
                version, 1L, "other-replica");
    }
}
