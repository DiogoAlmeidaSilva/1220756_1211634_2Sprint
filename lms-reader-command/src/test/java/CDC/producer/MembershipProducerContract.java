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
import pt.psoft.g1.psoftg1.outbox.Outbox;
import pt.psoft.g1.psoftg1.outbox.OutboxEvent;
import pt.psoft.g1.psoftg1.outbox.OutboxRepository;
import pt.psoft.g1.psoftg1.readermanagement.infrastructure.publishers.impl.ReaderEventsOutboxPublisherImpl;
import pt.psoft.g1.psoftg1.readermanagement.model.ReaderDetails;
import pt.psoft.g1.psoftg1.readermanagement.model.ReaderNumber;
import pt.psoft.g1.psoftg1.readermanagement.repositories.ReaderRepository;
import pt.psoft.g1.psoftg1.readermanagement.services.MembershipService;
import pt.psoft.g1.psoftg1.replication.PhotoTransfer;
import pt.psoft.g1.psoftg1.replication.ReaderEventFactory;
import pt.psoft.g1.psoftg1.replication.ReplicaIdentity;
import pt.psoft.g1.psoftg1.shared.model.MembershipEvents;
import pt.psoft.g1.psoftg1.shared.model.ReaderAccountEvents;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Checks the requests of a real closure, as they are stored in the outbox, against the contracts of the services that
 * receive them. The subclasses say where the contracts come from.
 */
public class MembershipProducerContract {
    private final OutboxRepository outbox = mock(OutboxRepository.class);

    @TestTemplate
    @ExtendWith(PactVerificationInvocationContextProvider.class)
    void testTemplate(PactVerificationContext context) {
        context.verifyInteraction();
    }

    @BeforeEach
    void before(PactVerificationContext context) {
        context.setTarget(new MessageTestTarget(List.of("CDC.producer")));
    }

    @PactVerifyProvider("a membership closure request")
    public MessageAndMetadata closureRequested() {
        service(reader()).requestClosure("2026/1");
        return stored(MembershipEvents.CLOSURE_REQUESTED);
    }

    @PactVerifyProvider("a reader account disable request")
    public MessageAndMetadata accountDisableRequested() {
        final ReaderDetails reader = reader();
        final MembershipService service = service(reader);
        service.requestClosure("2026/1");
        service.approveClosure(reader.getPendingClosureId());
        return stored(ReaderAccountEvents.ACCOUNT_DISABLE_REQUESTED);
    }

    private MembershipService service(ReaderDetails reader) {
        final ReaderRepository readers = mock(ReaderRepository.class);
        when(readers.findByReaderNumber("2026/1")).thenReturn(Optional.of(reader));
        when(readers.findByPendingClosureId(any())).thenReturn(Optional.of(reader));
        when(readers.save(reader)).thenReturn(reader);
        final ReplicaIdentity replica = mock(ReplicaIdentity.class);
        when(replica.getId()).thenReturn("replica");
        return new MembershipService(readers, new ReaderEventsOutboxPublisherImpl(
                new ReaderEventFactory(mock(PhotoTransfer.class)), new Outbox(outbox)), replica);
    }

    private static ReaderDetails reader() {
        final ReaderDetails reader = new ReaderDetails(new ReaderNumber("2026/1"), "ana@mail.com", "Ana Silva",
                "2000-01-01", "919191919", true, false, false, null, List.of());
        reader.awaitAccount(7L);
        reader.confirmAccount();
        return reader;
    }

    /** OutboxRelay sends the payload as it is and uses the type as routing key. */
    private MessageAndMetadata stored(String type) {
        final ArgumentCaptor<OutboxEvent> events = ArgumentCaptor.forClass(OutboxEvent.class);
        verify(outbox, atLeastOnce()).save(events.capture());
        final OutboxEvent event = events.getAllValues().stream().filter(stored -> type.equals(stored.getType()))
                .findFirst().orElseThrow();
        return new MessageAndMetadata(event.getPayload().getBytes(StandardCharsets.UTF_8),
                Map.of("Content-Type", "application/json", "routingKey", event.getType()));
    }
}
