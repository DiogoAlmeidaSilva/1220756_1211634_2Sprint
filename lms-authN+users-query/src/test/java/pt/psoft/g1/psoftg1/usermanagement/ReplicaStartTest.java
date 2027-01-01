package pt.psoft.g1.psoftg1.usermanagement;

import com.github.fridujo.rabbitmq.mock.compatibility.MockConnectionFactoryFactory;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.connection.CachingConnectionFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.rabbit.listener.SimpleMessageListenerContainer;
import org.springframework.boot.availability.ApplicationAvailability;
import org.springframework.boot.availability.ReadinessState;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.support.GenericApplicationContext;
import pt.psoft.g1.psoftg1.LMSUsersQuery;
import pt.psoft.g1.psoftg1.replication.ReplicaIdentity;
import pt.psoft.g1.psoftg1.shared.model.UserEvents;
import pt.psoft.g1.psoftg1.usermanagement.repositories.UserReadRepository;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.*;
import static pt.psoft.g1.psoftg1.usermanagement.UserQueryTest.json;

/**
 * Starts of an instance with and without the command side, using an in-memory RabbitMQ.
 */
class ReplicaStartTest {

    private final com.rabbitmq.client.ConnectionFactory broker = MockConnectionFactoryFactory.build();
    private final AtomicReference<GenericApplicationContext> starting = new AtomicReference<>();

    private ConfigurableApplicationContext start(final String database) {
        final ApplicationContextInitializer<GenericApplicationContext> mockBroker = context -> {
            context.registerBean(ConnectionFactory.class, () -> new CachingConnectionFactory(broker));
            starting.set(context);
        };
        return new SpringApplicationBuilder(LMSUsersQuery.class).initializers(mockBroker).run("--server.port=0",
                "--spring.datasource.url=jdbc:h2:mem:" + database + ";DB_CLOSE_DELAY=-1",
                "--spring.jmx.enabled=false", "--lms.seed.first-retry-ms=100", "--lms.seed.retry-ms=500");
    }

    private SimpleMessageListenerContainer startCommandSide() {
        final SimpleMessageListenerContainer commandSide = FakeCommandSide.create(new CachingConnectionFactory(broker),
                json(88L, "eva@mail.com", "Eva", true, 2), json(89L, "ivo@mail.com", "Ivo", false, 1));
        commandSide.start();
        return commandSide;
    }

    @Test
    void firstStartWaitsForTheCommandSideAndTheNextOnesDoNot() throws Exception {
        final CompletableFuture<ConfigurableApplicationContext> start = CompletableFuture
                .supplyAsync(() -> start("waiting"));
        await(() -> starting.get() != null && starting.get().isRunning());
        Thread.sleep(1500);
        assertFalse(start.isDone());
        assertEquals(ReadinessState.REFUSING_TRAFFIC,
                starting.get().getBean(ApplicationAvailability.class).getReadinessState());

        // an event sent meanwhile is handled after the copy
        new RabbitTemplate(new CachingConnectionFactory(broker)).convertAndSend(UserEvents.EXCHANGE,
                UserEvents.USER_UPDATED, json(88L, "eva@mail.com", "Eva Costa", true, 3));

        final SimpleMessageListenerContainer commandSide = startCommandSide();
        final String id;
        try (ConfigurableApplicationContext instance = start.get(30, TimeUnit.SECONDS)) {
            final UserReadRepository users = instance.getBean(UserReadRepository.class);
            assertEquals(ReadinessState.ACCEPTING_TRAFFIC,
                    instance.getBean(ApplicationAvailability.class).getReadinessState());
            assertTrue(users.findById(89L).isPresent());
            await(() -> users.findById(88L).orElseThrow().getFullName().equals("Eva Costa"));
            id = instance.getBean(ReplicaIdentity.class).getId();
        } finally {
            commandSide.stop();
        }

        // same database, without the command side
        try (ConfigurableApplicationContext instance = CompletableFuture.supplyAsync(() -> start("waiting")).get(30,
                TimeUnit.SECONDS)) {
            assertEquals(id, instance.getBean(ReplicaIdentity.class).getId());
            final UserReadRepository users = instance.getBean(UserReadRepository.class);
            users.delete(users.findById(89L).orElseThrow());

            // when the command side is back, the users are copied
            final SimpleMessageListenerContainer again = startCommandSide();
            try {
                await(() -> users.findById(89L).isPresent());
            } finally {
                again.stop();
            }
        }
    }

    @Test
    void eachInstanceHasItsOwnQueue() throws Exception {
        final SimpleMessageListenerContainer commandSide = startCommandSide();
        try (ConfigurableApplicationContext instance1 = start("first");
                ConfigurableApplicationContext instance2 = start("second")) {
            assertNotEquals(instance1.getBean(ReplicaIdentity.class).getId(),
                    instance2.getBean(ReplicaIdentity.class).getId());
            instance1.getBean(RabbitTemplate.class).convertAndSend(UserEvents.EXCHANGE, UserEvents.USER_CREATED,
                    json(100L, "ana@mail.com", "Ana", true, 0));
            await(() -> instance1.getBean(UserReadRepository.class).existsById(100L));
            await(() -> instance2.getBean(UserReadRepository.class).existsById(100L));
        } finally {
            commandSide.stop();
        }
    }

    private static void await(final BooleanSupplier condition) throws InterruptedException {
        for (int i = 0; i < 200 && !condition.getAsBoolean(); i++) {
            Thread.sleep(100);
        }
        assertTrue(condition.getAsBoolean(), "The condition was not met");
    }
}
