package pt.psoft.g1.psoftg1.usermanagement;

import com.github.fridujo.rabbitmq.mock.compatibility.MockConnectionFactoryFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.connection.CachingConnectionFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.support.GenericApplicationContext;
import pt.psoft.g1.psoftg1.LMSUsersCommand;
import pt.psoft.g1.psoftg1.outbox.OutboxRepository;
import pt.psoft.g1.psoftg1.usermanagement.model.Reader;
import pt.psoft.g1.psoftg1.usermanagement.model.Role;
import pt.psoft.g1.psoftg1.usermanagement.model.User;
import pt.psoft.g1.psoftg1.usermanagement.repositories.UserRepository;
import pt.psoft.g1.psoftg1.usermanagement.services.CreateUserCommand;
import pt.psoft.g1.psoftg1.usermanagement.services.DeleteUserCommand;
import pt.psoft.g1.psoftg1.usermanagement.services.UpdateUserCommand;
import pt.psoft.g1.psoftg1.usermanagement.services.UserCommandService;

import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Two instances of the command side, each with its own database, connected by an in-memory RabbitMQ.
 */
class UserReplicationTest {

    private static final com.rabbitmq.client.ConnectionFactory BROKER = MockConnectionFactoryFactory.build();

    private static ConfigurableApplicationContext instance1;
    private static ConfigurableApplicationContext instance2;

    @BeforeAll
    static void startInstances() {
        instance1 = start("users_1");
        instance2 = start("users_2");
    }

    @AfterAll
    static void stopInstances() {
        instance1.close();
        instance2.close();
    }

    private static ConfigurableApplicationContext start(final String database) {
        final ApplicationContextInitializer<GenericApplicationContext> mockBroker = context -> context
                .registerBean(ConnectionFactory.class, () -> {
                    final CachingConnectionFactory factory = new CachingConnectionFactory(BROKER);
                    factory.setPublisherConfirmType(CachingConnectionFactory.ConfirmType.SIMPLE);
                    return factory;
                });
        return new SpringApplicationBuilder(LMSUsersCommand.class).initializers(mockBroker).run("--server.port=0",
                "--spring.datasource.url=jdbc:h2:mem:" + database, "--spring.jmx.enabled=false",
                "--lms.replication.enabled=true", "--lms.outbox.delay-ms=100");
    }

    @Test
    void changesAreReplicatedToTheDatabaseOfTheOtherInstance() throws Exception {
        final UserCommandService commands1 = instance1.getBean(UserCommandService.class);
        final UserRepository users2 = instance2.getBean(UserRepository.class);

        final User ana = commands1.create(new CreateUserCommand("ana@mail.com", "Test12345_", "Ana", Role.READER));
        final Long id = ana.getId();
        await(() -> users2.findById(id).isPresent());
        final User replica = users2.findById(id).orElseThrow();
        assertInstanceOf(Reader.class, replica);
        assertEquals("ana@mail.com", replica.getUsername());
        assertEquals(ana.getPassword(), replica.getPassword());

        commands1.update(new UpdateUserCommand(id, "Ana Costa", "costa@mail.com", null, null));
        await(() -> users2.findByUsername("costa@mail.com").isPresent());
        assertEquals("Ana Costa", users2.findById(id).orElseThrow().getName().toString());

        commands1.delete(new DeleteUserCommand(id));
        await(() -> !users2.findById(id).orElseThrow().isEnabled());
        await(() -> instance1.getBean(OutboxRepository.class).count() == 0);
    }

    @Test
    void newInstanceCopiesTheUsersThatAlreadyExist() {
        final UserCommandService commands1 = instance1.getBean(UserCommandService.class);
        // more than a page
        for (int i = 0; i < 60; i++) {
            commands1.create(new CreateUserCommand("user" + i + "@mail.com", "Test12345_", "User", Role.READER));
        }
        final Long deleted = commands1
                .create(new CreateUserCommand("old@mail.com", "Test12345_", "Old", Role.LIBRARIAN)).getId();
        commands1.delete(new DeleteUserCommand(deleted));

        try (ConfigurableApplicationContext instance3 = start("users_3")) {
            // the copy ends before the application is considered started
            final UserRepository users3 = instance3.getBean(UserRepository.class);
            for (int i = 0; i < 60; i++) {
                assertTrue(users3.findByUsername("user" + i + "@mail.com").isPresent());
            }
            final User copy = users3.findById(deleted).orElseThrow();
            assertFalse(copy.isEnabled());
            assertEquals(1L, copy.getVersion());
        }
    }

    private static void await(final BooleanSupplier condition) throws InterruptedException {
        for (int i = 0; i < 100 && !condition.getAsBoolean(); i++) {
            Thread.sleep(100);
        }
        assertTrue(condition.getAsBoolean(), "The change was not replicated");
    }
}
