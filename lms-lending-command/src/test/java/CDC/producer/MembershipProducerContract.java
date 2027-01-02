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
import pt.psoft.g1.psoftg1.lendingmanagement.model.Lending;
import pt.psoft.g1.psoftg1.lendingmanagement.repositories.LendingRepository;
import pt.psoft.g1.psoftg1.outbox.Outbox;
import pt.psoft.g1.psoftg1.outbox.OutboxEvent;
import pt.psoft.g1.psoftg1.outbox.OutboxRepository;
import pt.psoft.g1.psoftg1.readermanagement.model.MembershipClosure;
import pt.psoft.g1.psoftg1.readermanagement.repositories.MembershipClosureRepository;
import pt.psoft.g1.psoftg1.readermanagement.services.MembershipClosureService;
import pt.psoft.g1.psoftg1.replication.LendingReplicationService;
import pt.psoft.g1.psoftg1.shared.model.MembershipEvents;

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
 * Checks the answers of a real verification, as they are stored in the outbox, against the contracts of
 * lms-reader-command. The subclasses say where the contracts come from.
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

    @PactVerifyProvider("a membership closure approval")
    public MessageAndMetadata closureApproved() {
        decide(List.of());
        return stored(MembershipEvents.CLOSURE_APPROVED);
    }

    @PactVerifyProvider("a membership closure refusal")
    public MessageAndMetadata closureRefused() {
        decide(List.of(mock(Lending.class)));
        return stored(MembershipEvents.CLOSURE_REFUSED);
    }

    private void decide(List<Lending> activeLendings) {
        final LendingRepository lendings = mock(LendingRepository.class);
        when(lendings.listOutstandingByReaderNumber("2026/1")).thenReturn(activeLendings);
        final MembershipClosureRepository closures = mock(MembershipClosureRepository.class);
        when(closures.findById(any())).thenReturn(Optional.of(new MembershipClosure("closure-1", "2026/1", 0)));
        new MembershipClosureService(mock(LendingReplicationService.class), lendings, closures, new Outbox(outbox))
                .decide("closure-1");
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
