package CDC.producer;

import au.com.dius.pact.provider.MessageAndMetadata;
import au.com.dius.pact.provider.PactVerifyProvider;
import au.com.dius.pact.provider.junit5.MessageTestTarget;
import au.com.dius.pact.provider.junit5.PactVerificationContext;
import au.com.dius.pact.provider.junit5.PactVerificationInvocationContextProvider;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.TestTemplate;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import pt.psoft.g1.psoftg1.outbox.Outbox;
import pt.psoft.g1.psoftg1.outbox.OutboxEvent;
import pt.psoft.g1.psoftg1.outbox.OutboxRepository;
import pt.psoft.g1.psoftg1.replication.ChangeStamp;
import pt.psoft.g1.psoftg1.replication.ReplicaIdentity;
import pt.psoft.g1.psoftg1.shared.model.ReaderAccountEvents;
import pt.psoft.g1.psoftg1.shared.repositories.ForbiddenNameRepository;
import pt.psoft.g1.psoftg1.usermanagement.infrastructure.UserEventsPublisherImpl;
import pt.psoft.g1.psoftg1.usermanagement.model.Reader;
import pt.psoft.g1.psoftg1.usermanagement.model.User;
import pt.psoft.g1.psoftg1.usermanagement.repositories.UserRepository;
import pt.psoft.g1.psoftg1.usermanagement.services.DisableReaderAccountCommand;
import pt.psoft.g1.psoftg1.usermanagement.services.EditUserMapper;
import pt.psoft.g1.psoftg1.usermanagement.services.UserCommandService;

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
 * Checks the answer after an account is really disabled, as it is stored in the outbox, against the contract of
 * lms-reader-command. The subclasses say where the contract comes from.
 */
public class ReaderAccountProducerContract {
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

    @PactVerifyProvider("a reader account disabled answer")
    public MessageAndMetadata accountDisabled() {
        final ChangeStamp stamp = new ChangeStamp(1767000000000L, "replica");
        final User account = Reader.newRegisteredReader(7L, "ana@mail.com", "hash", "Ana Silva", stamp);
        final UserRepository users = mock(UserRepository.class);
        when(users.findById(7L)).thenReturn(Optional.of(account));
        when(users.saveAndFlush(account)).thenReturn(account);
        final ReplicaIdentity replica = mock(ReplicaIdentity.class);
        when(replica.newChangeStamp()).thenReturn(stamp);

        new UserCommandService(users, mock(EditUserMapper.class), mock(ForbiddenNameRepository.class),
                new UserEventsPublisherImpl(new Outbox(outbox, new ObjectMapper())), replica)
                .disableReaderAccount(new DisableReaderAccountCommand("closure-1", 7L, "ana@mail.com"));

        return stored(ReaderAccountEvents.ACCOUNT_DISABLED);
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
