package pt.psoft.g1.psoftg1.replication.seed;

import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.listener.MessageListenerContainer;
import org.springframework.amqp.rabbit.listener.RabbitListenerEndpointRegistry;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import pt.psoft.g1.psoftg1.replication.ReplicaIdentity;
import pt.psoft.g1.psoftg1.usermanagement.api.UserRabbitmqController;

/**
 * On each start, copies the users of lms-authN+users-command, whose events this instance may have missed. The first time,
 * the instance is only ready (see /actuator/health/readiness) after the copy. If it already has data, it does not wait
 * for the command side and copies the users later.
 */
@Component
@EnableScheduling
@Order(10) // after the bootstrap
@RequiredArgsConstructor
public class ReplicaStarter implements CommandLineRunner {
    private static final Logger LOGGER = LoggerFactory.getLogger(ReplicaStarter.class);

    private final SeedClient seedClient;
    private final ReplicaIdentity replica;
    private final RabbitListenerEndpointRegistry listeners;

    @Value("${lms.seed.first-retry-ms:2000}")
    private long firstRetryMs;

    private volatile boolean ready;
    private volatile boolean seeded;

    @Override
    public void run(final String... args) throws InterruptedException {
        copyData();
        while (!seeded && !replica.isInitialized()) {
            Thread.sleep(firstRetryMs);
            copyData();
        }
        replica.markInitialized();
        events().start();
        ready = true;
    }

    @Scheduled(initialDelayString = "${lms.seed.retry-ms:30000}", fixedDelayString = "${lms.seed.retry-ms:30000}")
    public void seedLater() {
        if (!ready || seeded) {
            return;
        }
        // the events wait in the queue meanwhile, so that a user is not changed by both at the same time
        events().stop();
        try {
            copyData();
        } finally {
            events().start();
        }
    }

    private void copyData() {
        try {
            if (seedClient.isAnyCommandReady()) {
                seedClient.copyEverything();
                seeded = true;
            }
        } catch (final RuntimeException ex) {
            LOGGER.error("Could not copy the users of the command side, will try again: {}", ex.getMessage());
        }
    }

    private MessageListenerContainer events() {
        return listeners.getListenerContainer(UserRabbitmqController.ID);
    }
}
