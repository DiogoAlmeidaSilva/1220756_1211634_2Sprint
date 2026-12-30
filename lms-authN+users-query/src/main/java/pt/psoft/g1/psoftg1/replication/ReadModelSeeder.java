package pt.psoft.g1.psoftg1.replication;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.AmqpAdmin;
import org.springframework.amqp.core.QueueInformation;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.rabbit.listener.MessageListenerContainer;
import org.springframework.amqp.rabbit.listener.RabbitListenerEndpointRegistry;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import pt.psoft.g1.psoftg1.shared.model.UserEvents;
import pt.psoft.g1.psoftg1.usermanagement.api.UserRabbitmqController;
import pt.psoft.g1.psoftg1.usermanagement.services.UserProjection;

import java.util.Map;

/**
 * On each start, copies the users that already exist in lms-authN+users-command, whose events this instance may have
 * missed. If no instance of the command side is available, it tries again later.
 */
@Component
@EnableScheduling
@Order(10) // after the bootstrap
@RequiredArgsConstructor
public class ReadModelSeeder implements CommandLineRunner {
    private static final Logger LOGGER = LoggerFactory.getLogger(ReadModelSeeder.class);

    private final RabbitTemplate rabbitTemplate;
    private final AmqpAdmin amqpAdmin;
    private final RabbitListenerEndpointRegistry listeners;
    private final UserProjection userProjection;
    private final ObjectMapper objectMapper;

    private boolean started;
    private boolean seeded;

    @Override
    public synchronized void run(final String... args) {
        started = true;
        seed();
    }

    @Scheduled(initialDelayString = "${lms.seed.retry-ms:30000}", fixedDelayString = "${lms.seed.retry-ms:30000}")
    public synchronized void seedLater() {
        if (started && !seeded) {
            seed();
        }
    }

    private void seed() {
        try {
            final QueueInformation queue = amqpAdmin.getQueueInfo(UserEvents.SEED_QUEUE);
            if (queue == null || queue.getConsumerCount() == 0) {
                return;
            }
            // the events wait in the queue meanwhile, so that a user is not changed by both at the same time
            final MessageListenerContainer events = listeners.getListenerContainer(UserRabbitmqController.ID);
            events.stop();
            try {
                copyEverything();
                seeded = true;
            } finally {
                events.start();
            }
        } catch (final RuntimeException ex) {
            LOGGER.error("Could not copy the users of the command side, will try again: {}", ex.getMessage());
        }
    }

    private void copyEverything() {
        SeedPage page;
        long after = 0;
        do {
            page = request(after);
            page.users().forEach(userProjection::apply);
            if (!page.last()) {
                after = page.users().getLast().id();
            }
        } while (!page.last());
    }

    private SeedPage request(final long after) {
        try {
            final Object answer = rabbitTemplate.convertSendAndReceive("", UserEvents.SEED_QUEUE,
                    objectMapper.writeValueAsString(Map.of("after", after)));
            if (answer == null) {
                throw new IllegalStateException("The seed request was not answered in time");
            }
            return objectMapper.readValue(answer.toString(), SeedPage.class);
        } catch (final JsonProcessingException ex) {
            throw new IllegalStateException("Invalid seed message", ex);
        }
    }
}
