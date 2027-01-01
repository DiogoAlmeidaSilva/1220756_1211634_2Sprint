package CDC.producer;

import au.com.dius.pact.provider.MessageAndMetadata;
import au.com.dius.pact.provider.PactVerifyProvider;
import au.com.dius.pact.provider.junit5.MessageTestTarget;
import au.com.dius.pact.provider.junit5.PactVerificationContext;
import au.com.dius.pact.provider.junit5.PactVerificationInvocationContextProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.TestTemplate;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import pt.psoft.g1.psoftg1.bookmanagement.publishers.BookEventsPublisher;
import pt.psoft.g1.psoftg1.bookmanagement.repositories.BookRepository;
import pt.psoft.g1.psoftg1.genremanagement.model.Genre;
import pt.psoft.g1.psoftg1.genremanagement.repositories.GenreRepository;
import pt.psoft.g1.psoftg1.genremanagement.services.GenreMergeService;
import pt.psoft.g1.psoftg1.outbox.Outbox;
import pt.psoft.g1.psoftg1.outbox.OutboxEvent;
import pt.psoft.g1.psoftg1.outbox.OutboxRepository;
import pt.psoft.g1.psoftg1.replication.ReplicaIdentity;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Checks the event of a real merge, as it is stored in the outbox, against the contracts of its consumers. The subclasses
 * say where the contracts come from.
 */
public class GenreMergeProducerContract {
    @TestTemplate
    @ExtendWith(PactVerificationInvocationContextProvider.class)
    void testTemplate(PactVerificationContext context) {
        context.verifyInteraction();
    }

    @BeforeEach
    void before(PactVerificationContext context) {
        context.setTarget(new MessageTestTarget(List.of("CDC.producer")));
    }

    @PactVerifyProvider("a genre merged event")
    public MessageAndMetadata genreMerged() {
        final GenreRepository genres = mock(GenreRepository.class);
        when(genres.lockByNames(any())).thenReturn(List.of(new Genre("Fantasia"), new Genre("Romance")));
        final ReplicaIdentity replica = mock(ReplicaIdentity.class);
        when(replica.getId()).thenReturn("replica");
        final OutboxRepository outbox = mock(OutboxRepository.class);

        new GenreMergeService(genres, mock(BookRepository.class), mock(BookEventsPublisher.class), new Outbox(outbox),
                replica).merge("Fantasia", "Romance");

        final ArgumentCaptor<OutboxEvent> event = ArgumentCaptor.forClass(OutboxEvent.class);
        verify(outbox).save(event.capture());
        // OutboxRelay sends the payload as it is and uses the type as routing key
        return new MessageAndMetadata(event.getValue().getPayload().getBytes(StandardCharsets.UTF_8),
                Map.of("Content-Type", "application/json", "routingKey", event.getValue().getType()));
    }
}
