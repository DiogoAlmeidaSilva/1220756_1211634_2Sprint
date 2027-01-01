package pt.psoft.g1.psoftg1.outbox;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.SchedulingConfigurer;
import org.springframework.scheduling.config.ScheduledTaskRegistrar;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;

@Profile("!test")
@Component
@EnableScheduling
public class OutboxScheduler implements SchedulingConfigurer {
    private static final Logger LOGGER = LoggerFactory.getLogger(OutboxScheduler.class);

    private final OutboxRelay outboxRelay;
    private final Duration delay;
    private final Duration maxDelay;

    private int failures;

    public OutboxScheduler(OutboxRelay outboxRelay, @Value("${lms.outbox.delay}") Duration delay,
            @Value("${lms.outbox.max-delay}") Duration maxDelay) {
        this.outboxRelay = outboxRelay;
        this.delay = delay;
        this.maxDelay = maxDelay;
    }

    @Override
    public void configureTasks(ScheduledTaskRegistrar registrar) {
        registrar.addTriggerTask(this::sendPending, context -> Instant.now().plus(nextDelay()));
    }

    void sendPending() {
        try {
            outboxRelay.sendPending();
            failures = 0;
        } catch (RuntimeException e) {
            failures++;
            LOGGER.error("Events kept in the outbox, will try again in {}: {}", nextDelay(), e.getMessage());
        }
    }

    /**
     * Doubles after each consecutive failure: 1 s, 2 s, 4 s... up to the maximum.
     */
    Duration nextDelay() {
        Duration next = delay;
        for (int i = 1; i < failures && next.compareTo(maxDelay) < 0; i++)
            next = next.multipliedBy(2);
        return failures > 1 && next.compareTo(maxDelay) > 0 ? maxDelay : next;
    }
}
