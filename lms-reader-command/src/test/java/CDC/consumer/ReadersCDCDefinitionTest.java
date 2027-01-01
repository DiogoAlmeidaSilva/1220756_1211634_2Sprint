package CDC.consumer;

import au.com.dius.pact.consumer.MessagePactBuilder;
import au.com.dius.pact.consumer.dsl.PactDslJsonBody;
import au.com.dius.pact.consumer.junit5.PactConsumerTest;
import au.com.dius.pact.consumer.junit5.PactTestFor;
import au.com.dius.pact.consumer.junit5.ProviderType;
import au.com.dius.pact.core.model.PactSpecVersion;
import au.com.dius.pact.core.model.V4Interaction;
import au.com.dius.pact.core.model.V4Pact;
import au.com.dius.pact.core.model.annotations.Pact;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import pt.psoft.g1.psoftg1.genremanagement.api.GenreMergeListener;
import pt.psoft.g1.psoftg1.genremanagement.api.GenreMergedAMQP;
import pt.psoft.g1.psoftg1.genremanagement.services.GenreMergeService;
import pt.psoft.g1.psoftg1.shared.model.GenreEvents;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/**
 * What this service needs from the events of lms-books-command. The contract is only written to target/pacts if the real
 * listener can read the message. When it changes, copy it to lms-books-command/src/test/resources/pacts, where
 * GenreMergeProducerCDCIT checks it.
 */
@PactConsumerTest
class ReadersCDCDefinitionTest {
    private static final String PROVIDER = "genre_event-producer";

    @Pact(provider = PROVIDER, consumer = "reader_genre_merged-consumer")
    V4Pact genreMerged(MessagePactBuilder builder) {
        return builder.expectsToReceive("a genre merged event")
                .withMetadata(Map.of("Content-Type", "application/json", "routingKey", GenreEvents.GENRE_MERGED))
                .withContent(new PactDslJsonBody().stringType("redundantGenre", "Sci-Fi")
                        .stringType("targetGenre", "Science Fiction").integerType("mergedAt", 1767000000000L)
                        .stringType("mergedBy", "books-replica"))
                .toPact();
    }

    @Test
    @PactTestFor(providerName = PROVIDER, pactMethod = "genreMerged", providerType = ProviderType.ASYNCH, pactVersion = PactSpecVersion.V4)
    void readsGenreMerged(List<V4Interaction.AsynchronousMessage> messages) {
        final GenreMergeService service = mock(GenreMergeService.class);

        assertEquals(1, messages.size());
        final String json = messages.get(0).getContents().getContents().valueAsString();
        new GenreMergeListener(service)
                .receive(new Message(json.getBytes(StandardCharsets.UTF_8), new MessageProperties()));

        verify(service).applyAndPublish(
                new GenreMergedAMQP("Sci-Fi", "Science Fiction", 1767000000000L, "books-replica"));
    }
}
