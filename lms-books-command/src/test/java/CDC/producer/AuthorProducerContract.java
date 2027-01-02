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
import pt.psoft.g1.psoftg1.authormanagement.api.AuthorViewAMQPMapperImpl;
import pt.psoft.g1.psoftg1.authormanagement.infrastructure.publishers.impl.AuthorEventsOutboxPublisherImpl;
import pt.psoft.g1.psoftg1.authormanagement.model.Author;
import pt.psoft.g1.psoftg1.authormanagement.publishers.AuthorEventsPublisher;
import pt.psoft.g1.psoftg1.bookmanagement.api.BookViewAMQPMapper;
import pt.psoft.g1.psoftg1.outbox.Outbox;
import pt.psoft.g1.psoftg1.outbox.OutboxEvent;
import pt.psoft.g1.psoftg1.outbox.OutboxRepository;
import pt.psoft.g1.psoftg1.replication.CatalogEventFactory;
import pt.psoft.g1.psoftg1.replication.ChangeStamp;
import pt.psoft.g1.psoftg1.replication.PhotoAMQP;
import pt.psoft.g1.psoftg1.replication.PhotoTransfer;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Checks the author events, as they are stored in the
 * outbox, against the contracts of the services that receive them. The subclasses say where the contracts come from.
 */
public class AuthorProducerContract {
    private final OutboxRepository outbox = mock(OutboxRepository.class);
    private final AuthorEventsPublisher publisher = new AuthorEventsOutboxPublisherImpl(new CatalogEventFactory(
            mock(BookViewAMQPMapper.class), new AuthorViewAMQPMapperImpl(), photos()), new Outbox(outbox));

    @TestTemplate
    @ExtendWith(PactVerificationInvocationContextProvider.class)
    void testTemplate(PactVerificationContext context) {
        context.verifyInteraction();
    }

    @BeforeEach
    void before(PactVerificationContext context) {
        context.setTarget(new MessageTestTarget(List.of("CDC.producer")));
    }

    @PactVerifyProvider("an author created event")
    public MessageAndMetadata authorCreated() {
        publisher.sendAuthorCreated(author(0L));
        return stored();
    }

    @PactVerifyProvider("an author updated event")
    public MessageAndMetadata authorUpdated() {
        publisher.sendAuthorUpdated(author(1L));
        return stored();
    }

    private static Author author(long version) {
        final Author author = Author.withNumber(1L, "José Saramago", "short bio", "photo.png");
        author.markCreated(new ChangeStamp(version, 1767000000000L, "replica"),
                new ChangeStamp(0L, 1767000000000L, "replica"));
        return author;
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
