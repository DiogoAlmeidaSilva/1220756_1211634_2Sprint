package pt.psoft.g1.psoftg1.outbox;

import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@ConditionalOnProperty(name = "lms.replication.enabled", matchIfMissing = true)
@Component
@EnableScheduling
@RequiredArgsConstructor
public class OutboxScheduler {
    private static final Logger LOGGER = LoggerFactory.getLogger(OutboxScheduler.class);

    private final OutboxRelay outboxRelay;

    @Scheduled(fixedDelayString = "${lms.outbox.delay-ms:1000}")
    public void sendPending() {
        try {
            outboxRelay.sendPending();
        } catch (RuntimeException e) {
            LOGGER.error("Events kept in the outbox, will try again: {}", e.getMessage());
        }
    }
}
