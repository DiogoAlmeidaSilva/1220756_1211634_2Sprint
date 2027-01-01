package pt.psoft.g1.psoftg1.replication.seed;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.core.AmqpAdmin;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueInformation;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import pt.psoft.g1.psoftg1.authormanagement.api.AuthorViewAMQP;
import pt.psoft.g1.psoftg1.bookmanagement.api.BookViewAMQP;
import pt.psoft.g1.psoftg1.genremanagement.api.GenreMergedAMQP;
import pt.psoft.g1.psoftg1.genremanagement.services.GenreMergeService;
import pt.psoft.g1.psoftg1.replication.CatalogReplicationService;
import pt.psoft.g1.psoftg1.replication.ReplicaIdentity;
import pt.psoft.g1.psoftg1.replication.seed.SeedRequest.Kind;

import java.util.UUID;
import java.util.function.Consumer;

@RequiredArgsConstructor
public class SeedClient {
    private static final int MAX_ATTEMPTS = 12;

    private final RabbitTemplate rabbitTemplate;
    private final AmqpAdmin amqpAdmin;
    private final Queue seedQueue;
    private final ReplicaIdentity replica;
    private final CatalogReplicationService replicationService;
    private final GenreMergeService genreMergeService;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final String copyId = UUID.randomUUID().toString();

    public int countReadyReplicas() {
        final QueueInformation information = amqpAdmin.getQueueInfo(seedQueue.getName());
        return information == null ? 0 : information.getConsumerCount();
    }

    public void copyEverything() {
        copy(replicationService::apply, replicationService::apply, genreMergeService::apply);
    }

    public void copyAndPublishEverything() {
        copy(replicationService::applyAndPublish, replicationService::applyAndPublish,
                genreMergeService::applyAndPublish);
    }

    private void copy(Consumer<AuthorViewAMQP> authorConsumer, Consumer<BookViewAMQP> bookConsumer,
            Consumer<GenreMergedAMQP> mergeConsumer) {
        SeedPage page;
        String after = "0";
        do {
            page = request(Kind.AUTHORS, after);
            page.authors().forEach(authorConsumer);
            if (!page.last())
                after = String.valueOf(page.authors().getLast().getAuthorNumber());
        } while (!page.last());

        after = "";
        do {
            page = request(Kind.BOOKS, after);
            page.authors().forEach(authorConsumer);
            page.books().forEach(bookConsumer);
            if (!page.last())
                after = page.books().getLast().getIsbn();
        } while (!page.last());

        // After the books, so that only the ones unknown to the other replica still have to be moved
        if (page.genreMerges() != null)
            page.genreMerges().forEach(mergeConsumer);
    }

    private SeedPage request(Kind kind, String after) {
        final SeedRequest request = new SeedRequest(copyId, kind, after);
        for (int attempt = 0; attempt < MAX_ATTEMPTS; attempt++) {
            final SeedPage page = send(request);
            if (page != null && page.ready() && !replica.getId().equals(page.replicaId()))
                return page;
        }
        throw new IllegalStateException("No replica is ready to answer the seed request");
    }

    private SeedPage send(SeedRequest request) {
        try {
            final Object answer = rabbitTemplate.convertSendAndReceive("", seedQueue.getName(),
                    objectMapper.writeValueAsString(request));
            return answer == null ? null : objectMapper.readValue(answer.toString(), SeedPage.class);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Invalid seed message", e);
        }
    }
}
