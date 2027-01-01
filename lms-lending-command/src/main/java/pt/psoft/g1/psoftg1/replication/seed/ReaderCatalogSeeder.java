package pt.psoft.g1.psoftg1.replication.seed;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.AmqpAdmin;
import org.springframework.amqp.core.QueueInformation;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import pt.psoft.g1.psoftg1.replication.LendingReplicationService;
import pt.psoft.g1.psoftg1.shared.model.ReaderEvents;

import java.util.Map;

/**
 * Copies the readers that already existed in lms-reader when this replica started. Later changes arrive as events.
 */
@RequiredArgsConstructor
public class ReaderCatalogSeeder {
    private static final Logger LOGGER = LoggerFactory.getLogger(ReaderCatalogSeeder.class);

    private final RabbitTemplate rabbitTemplate;
    private final AmqpAdmin amqpAdmin;
    private final LendingReplicationService replicationService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    private volatile boolean seeded;

    @Scheduled(fixedDelayString = "${lms.seed.retry-ms:30000}")
    public void seed() {
        if (seeded)
            return;
        try {
            final QueueInformation queue = amqpAdmin.getQueueInfo(ReaderEvents.SEED_QUEUE);
            if (queue == null || queue.getConsumerCount() == 0)
                throw new IllegalStateException("lms-reader is not ready");
            copyReaders();
            seeded = true;
        } catch (RuntimeException e) {
            LOGGER.error("Could not copy the readers from lms-reader, will try again: {}", e.getMessage());
        }
    }

    private void copyReaders() {
        ReaderCatalogPage page;
        String after = "";
        do {
            page = request(after);
            page.readers().forEach(replicationService::apply);
            if (!page.last())
                after = page.readers().getLast().getReaderNumber();
        } while (!page.last());
    }

    private ReaderCatalogPage request(String after) {
        try {
            final Object answer = rabbitTemplate.convertSendAndReceive("", ReaderEvents.SEED_QUEUE,
                    objectMapper.writeValueAsString(Map.of("after", after)));
            if (answer == null)
                throw new IllegalStateException("The request was not answered in time");
            return objectMapper.readValue(answer.toString(), ReaderCatalogPage.class);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Invalid seed message", e);
        }
    }
}
