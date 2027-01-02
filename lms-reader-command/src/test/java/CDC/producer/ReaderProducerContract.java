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
import pt.psoft.g1.psoftg1.genremanagement.model.Genre;
import pt.psoft.g1.psoftg1.outbox.Outbox;
import pt.psoft.g1.psoftg1.outbox.OutboxEvent;
import pt.psoft.g1.psoftg1.outbox.OutboxRepository;
import pt.psoft.g1.psoftg1.readermanagement.infrastructure.publishers.impl.ReaderEventsOutboxPublisherImpl;
import pt.psoft.g1.psoftg1.readermanagement.model.ReaderDetails;
import pt.psoft.g1.psoftg1.readermanagement.model.ReaderNumber;
import pt.psoft.g1.psoftg1.readermanagement.publishers.ReaderEventsPublisher;
import pt.psoft.g1.psoftg1.replication.ChangeStamp;
import pt.psoft.g1.psoftg1.replication.PhotoAMQP;
import pt.psoft.g1.psoftg1.replication.PhotoTransfer;
import pt.psoft.g1.psoftg1.replication.ReaderEventFactory;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Checks the reader events and the request of an account, as they are stored in the
 * outbox, against the contracts of the services that receive them. The subclasses say where the contracts come from.
 */
public class ReaderProducerContract {
    private final OutboxRepository outbox = mock(OutboxRepository.class);
    private final ReaderEventsPublisher publisher = new ReaderEventsOutboxPublisherImpl(
            new ReaderEventFactory(photos()), new Outbox(outbox));

    @TestTemplate
    @ExtendWith(PactVerificationInvocationContextProvider.class)
    void testTemplate(PactVerificationContext context) {
        context.verifyInteraction();
    }

    @BeforeEach
    void before(PactVerificationContext context) {
        context.setTarget(new MessageTestTarget(List.of("CDC.producer")));
    }

    @PactVerifyProvider("a reader created event")
    public MessageAndMetadata readerCreated() {
        publisher.sendReaderCreated(reader(0L));
        return stored();
    }

    @PactVerifyProvider("a reader updated event")
    public MessageAndMetadata readerUpdated() {
        publisher.sendReaderUpdated(reader(1L));
        return stored();
    }

    @PactVerifyProvider("a reader account request")
    public MessageAndMetadata accountRequested() {
        final ReaderDetails reader = reader(0L);
        reader.awaitAccount(7L);
        publisher.sendAccountRequested(reader, "hash");
        return stored();
    }

    private static ReaderDetails reader(long version) {
        final ReaderDetails reader = new ReaderDetails(new ReaderNumber("2026/1"), "ana@mail.com", "Ana Silva",
                "2000-01-01", "919191919", true, true, true, "photo.png", List.of(new Genre("Fantasia")));
        reader.markCreated(new ChangeStamp(version, 1767000000000L, "replica"),
                new ChangeStamp(0L, 1767000000000L, "replica"));
        return reader;
    }

    private static PhotoTransfer photos() {
        final PhotoTransfer photos = mock(PhotoTransfer.class);
        when(photos.toEvent(any())).thenReturn(new PhotoAMQP("photo.png", "foto".getBytes(StandardCharsets.UTF_8)));
        return photos;
    }

    /** OutboxRelay sends the payload as it is and uses the type as routing key. */
    private MessageAndMetadata stored() {
        final ArgumentCaptor<OutboxEvent> event = ArgumentCaptor.forClass(OutboxEvent.class);
        verify(outbox).save(event.capture());
        return new MessageAndMetadata(event.getValue().getPayload().getBytes(StandardCharsets.UTF_8),
                Map.of("Content-Type", "application/json", "routingKey", event.getValue().getType()));
    }
}
