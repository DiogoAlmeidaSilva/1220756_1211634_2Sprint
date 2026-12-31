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
import pt.psoft.g1.psoftg1.shared.model.BookEvents;

import java.util.Map;
import java.util.UUID;

/**
 * Copies the books that already existed in lms-books when this replica started. Later changes arrive as events.
 */
@RequiredArgsConstructor
public class BookCatalogSeeder {
    private static final Logger LOGGER = LoggerFactory.getLogger(BookCatalogSeeder.class);
    private static final int MAX_ATTEMPTS = 12;

    private final RabbitTemplate rabbitTemplate;
    private final AmqpAdmin amqpAdmin;
    private final LendingReplicationService replicationService;
    private final ObjectMapper objectMapper = new ObjectMapper();
    // identifies this copy, so that lms-books reads its pending events only once and not for each page
    private final String copyId = UUID.randomUUID().toString();

    private volatile boolean seeded;

    @Scheduled(fixedDelayString = "${lms.seed.retry-ms:30000}")
    public void seed() {
        if (seeded)
            return;
        try {
            if (!isBooksReady())
                throw new IllegalStateException("lms-books is not ready");
            copyBooks();
            seeded = true;
        } catch (RuntimeException e) {
            LOGGER.error("Could not copy the books from lms-books, will try again: {}", e.getMessage());
        }
    }

    private boolean isBooksReady() {
        final QueueInformation information = amqpAdmin.getQueueInfo(BookEvents.SEED_QUEUE);
        return information != null && information.getConsumerCount() > 0;
    }

    private void copyBooks() {
        BookCatalogPage page;
        String after = "";
        do {
            page = request(after);
            page.books().forEach(replicationService::apply);
            if (!page.last())
                after = page.books().getLast().getIsbn();
        } while (!page.last());
    }

    private BookCatalogPage request(String after) {
        for (int attempt = 0; attempt < MAX_ATTEMPTS; attempt++) {
            final BookCatalogPage page = send(after);
            if (page.ready())
                return page;
        }
        throw new IllegalStateException("No replica of lms-books is ready to answer the seed request");
    }

    private BookCatalogPage send(String after) {
        try {
            final Object answer = rabbitTemplate.convertSendAndReceive("", BookEvents.SEED_QUEUE,
                    objectMapper.writeValueAsString(Map.of("copyId", copyId, "kind", "BOOKS", "after", after)));
            if (answer == null)
                throw new IllegalStateException("The request was not answered in time");
            return objectMapper.readValue(answer.toString(), BookCatalogPage.class);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Invalid seed message", e);
        }
    }
}
