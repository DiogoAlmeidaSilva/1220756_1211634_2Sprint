package pt.psoft.g1.psoftg1.replication.seed;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.core.AmqpAdmin;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueInformation;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import pt.psoft.g1.psoftg1.replication.LendingReplicationService;
import pt.psoft.g1.psoftg1.replication.ReplicaIdentity;
import pt.psoft.g1.psoftg1.replication.seed.SeedRequest.Kind;

/**
 * Copies readers and lendings from another replica of this service.
 */
@RequiredArgsConstructor
public class SeedClient {
    private static final int MAX_ATTEMPTS = 5;

    private final RabbitTemplate rabbitTemplate;
    private final AmqpAdmin amqpAdmin;
    private final Queue seedQueue;
    private final ReplicaIdentity replica;
    private final LendingReplicationService replicationService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public int countReadyReplicas() {
        final QueueInformation information = amqpAdmin.getQueueInfo(seedQueue.getName());
        return information == null ? 0 : information.getConsumerCount();
    }

    public void copyEverything() {
        SeedPage page;
        String after = "";
        do {
            page = request(new SeedRequest(Kind.READERS, after));
            page.readers().forEach(replicationService::copy);
            if (!page.last())
                after = page.readers().getLast().getReaderNumber();
        } while (!page.last());

        after = "";
        do {
            page = request(new SeedRequest(Kind.LENDINGS, after));
            page.lendings().forEach(replicationService::apply);
            if (!page.last())
                after = page.lendings().getLast().getLendingNumber();
        } while (!page.last());
    }

    private SeedPage request(SeedRequest request) {
        for (int attempt = 0; attempt < MAX_ATTEMPTS; attempt++) {
            final SeedPage page = send(request);
            if (!replica.getId().equals(page.replicaId()))
                return page;
        }
        throw new IllegalStateException("No other replica answered the seed request");
    }

    private SeedPage send(SeedRequest request) {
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
