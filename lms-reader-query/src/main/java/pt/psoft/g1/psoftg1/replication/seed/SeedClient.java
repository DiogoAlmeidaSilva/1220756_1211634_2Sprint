package pt.psoft.g1.psoftg1.replication.seed;

import pt.psoft.g1.psoftg1.readermanagement.api.ReaderViewAMQP;
import org.springframework.dao.DataIntegrityViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.core.AmqpAdmin;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueInformation;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import pt.psoft.g1.psoftg1.replication.ReaderReplicationService;

@RequiredArgsConstructor
public class SeedClient {
    private static final Logger LOGGER = LoggerFactory.getLogger(SeedClient.class);

    private final RabbitTemplate rabbitTemplate;
    private final AmqpAdmin amqpAdmin;
    private final Queue seedQueue;
    private final ReaderReplicationService replicationService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public boolean isAnyCommandReady() {
        final QueueInformation information = amqpAdmin.getQueueInfo(seedQueue.getName());
        return information != null && information.getConsumerCount() > 0;
    }

    public void copyEverything() {
        SeedPage page;
        String after = "";
        do {
            page = request(new SeedRequest(after));
            page.readers().forEach(this::store);
            if (!page.last())
                after = page.readers().getLast().getReaderNumber();
        } while (!page.last());
    }

    private void store(ReaderViewAMQP reader) {
        try {
            replicationService.apply(reader);
        } catch (DataIntegrityViolationException e) {
            LOGGER.error("Reader {} could not be stored: {}", reader.getReaderNumber(), e.getMessage());
        }
    }

    private SeedPage request(SeedRequest request) {
        try {
            final Object answer = rabbitTemplate.convertSendAndReceive("", seedQueue.getName(),
                    objectMapper.writeValueAsString(request));
            if (answer == null)
                throw new IllegalStateException("The seed request was not answered in time");
            return objectMapper.readValue(answer.toString(), SeedPage.class);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Invalid seed message", e);
        }
    }
}
