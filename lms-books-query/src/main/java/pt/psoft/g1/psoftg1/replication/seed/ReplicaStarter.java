package pt.psoft.g1.psoftg1.replication.seed;

import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.listener.RabbitListenerEndpointRegistry;
import org.springframework.boot.CommandLineRunner;
import org.springframework.scheduling.annotation.Scheduled;
import pt.psoft.g1.psoftg1.bookmanagement.api.BookRabbitmqController;
import pt.psoft.g1.psoftg1.replication.ReplicaIdentity;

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
        copyData();
        while (!seeded && !replica.isInitialized()) {
            Thread.sleep(RETRY_MS);
            copyData();
        }

        replica.markInitialized();
        listeners.getListenerContainer(BookRabbitmqController.ID).start();
        ready = true;
    }

    @Scheduled(initialDelayString = "${lms.seed.retry-ms:30000}", fixedDelayString = "${lms.seed.retry-ms:30000}")
    public void seedLater() {
        if (ready && !seeded)
            copyData();
    }

    private void copyData() {
        try {
            if (seedClient.isAnyCommandReady()) {
                seedClient.copyEverything();
                seeded = true;
            }
        } catch (RuntimeException e) {
            LOGGER.error("Could not copy the data from a command replica, will try again: {}", e.getMessage());
        }
    }
}
