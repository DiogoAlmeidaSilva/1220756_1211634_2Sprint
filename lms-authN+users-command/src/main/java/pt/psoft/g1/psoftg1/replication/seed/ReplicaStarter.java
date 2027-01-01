package pt.psoft.g1.psoftg1.replication.seed;

import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.listener.RabbitListenerEndpointRegistry;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.scheduling.annotation.Scheduled;
import pt.psoft.g1.psoftg1.usermanagement.api.ReaderAccountRabbitmqController;
import pt.psoft.g1.psoftg1.usermanagement.api.UserRabbitmqController;
import pt.psoft.g1.psoftg1.replication.ReplicaIdentity;

@Order(10)
@RequiredArgsConstructor
public class ReplicaStarter implements CommandLineRunner {
    private static final Logger LOGGER = LoggerFactory.getLogger(ReplicaStarter.class);
    private static final long RETRY_MS = 2000;

    private final SeedClient seedClient;
    private final ReplicaIdentity replica;
    private final RabbitListenerEndpointRegistry listeners;

    private volatile boolean ready;
    private volatile boolean seeded;

    @Override
    public void run(String... args) throws InterruptedException {
        while (!hasData())
            Thread.sleep(RETRY_MS);

        replica.markInitialized();
        listeners.getListenerContainer(UserRabbitmqController.ID).start();
        listeners.getListenerContainer(SeedRequestListener.ID).start();
        listeners.getListenerContainer(ReaderAccountRabbitmqController.ID).start();
        ready = true;
    }

    private boolean hasData() {
        try {
            if (seedClient.countReadyReplicas() > 0) {
                seedClient.copyEverything();
                seeded = true;
            }
            return true;
        } catch (RuntimeException e) {
            LOGGER.error("Could not copy the data from another replica: {}", e.getMessage());
            return replica.isInitialized();
        }
    }

    @Scheduled(initialDelayString = "${lms.seed.retry-ms:30000}", fixedDelayString = "${lms.seed.retry-ms:30000}")
    public void seedLater() {
        if (!ready || seeded)
            return;
        try {
            if (seedClient.countReadyReplicas() > 1) {
                seedClient.copyEverything();
                seeded = true;
            }
        } catch (RuntimeException e) {
            LOGGER.error("Could not copy the data from another replica, will try again: {}", e.getMessage());
        }
    }
}
