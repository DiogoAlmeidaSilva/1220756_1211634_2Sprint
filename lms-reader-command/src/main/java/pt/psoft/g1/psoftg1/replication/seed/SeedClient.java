package pt.psoft.g1.psoftg1.replication.seed;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.core.AmqpAdmin;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueInformation;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import pt.psoft.g1.psoftg1.genremanagement.api.GenreMergedAMQP;
import pt.psoft.g1.psoftg1.genremanagement.services.GenreMergeService;
import pt.psoft.g1.psoftg1.readermanagement.api.ReaderViewAMQP;
import pt.psoft.g1.psoftg1.replication.ReaderReplicationService;
import pt.psoft.g1.psoftg1.replication.ReplicaIdentity;

import java.util.function.Consumer;

@RequiredArgsConstructor
public class SeedClient {
    private static final int MAX_ATTEMPTS = 5;

    private final RabbitTemplate rabbitTemplate;
    private final AmqpAdmin amqpAdmin;
    private final Queue seedQueue;
    private final ReplicaIdentity replica;
    private final ReaderReplicationService replicationService;
    private final GenreMergeService genreMergeService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public int countReadyReplicas() {
        final QueueInformation information = amqpAdmin.getQueueInfo(seedQueue.getName());
        return information == null ? 0 : information.getConsumerCount();
    }

    public void copyEverything() {
        copy(replicationService::apply, genreMergeService::apply);
    }

    public void copyAndPublishEverything() {
        copy(replicationService::applyAndPublish, genreMergeService::applyAndPublish);
    }

    private void copy(Consumer<ReaderViewAMQP> consumer, Consumer<GenreMergedAMQP> mergeConsumer) {
        SeedPage page;
        String after = "";
        do {
            page = request(new SeedRequest(after));
            page.readers().forEach(consumer);
            if (!page.last())
                after = page.readers().getLast().getReaderNumber();
        } while (!page.last());

        // After the readers, so that only the ones unknown to the other replica still have to be changed
        if (page.genreMerges() != null)
            page.genreMerges().forEach(mergeConsumer);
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
