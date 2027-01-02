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
import pt.psoft.g1.psoftg1.genremanagement.services.GenreMergeService;
import pt.psoft.g1.psoftg1.readermanagement.api.ReaderEventsListener;
import pt.psoft.g1.psoftg1.readermanagement.services.MembershipService;
import pt.psoft.g1.psoftg1.readermanagement.services.ReaderAccountService;
import pt.psoft.g1.psoftg1.replication.ReaderReplicationService;
import pt.psoft.g1.psoftg1.replication.seed.QueueBarrier;
import pt.psoft.g1.psoftg1.shared.model.MembershipEvents;
import pt.psoft.g1.psoftg1.shared.model.ReaderAccountEvents;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/**
 * What this service needs from the answers of lms-lending-command and lms-authN+users-command while it closes a
 * membership. The contracts are only written to target/pacts if the real listener can read the messages. When they
 * change, copy them to src/test/resources/pacts of the service that answers, where its producer test checks them.
 */
@PactConsumerTest
class MembershipCDCDefinitionTest {
    private static final String LENDINGS = "membership_closure_event-producer";
    private static final String USERS = "reader_account_event-producer";

    private final MembershipService service = mock(MembershipService.class);
    private final ReaderEventsListener listener = new ReaderEventsListener(mock(ReaderReplicationService.class),
            mock(GenreMergeService.class), mock(ReaderAccountService.class), service, mock(QueueBarrier.class));

    @Pact(provider = LENDINGS, consumer = "reader_closure_approved-consumer")
    V4Pact closureApproved(MessagePactBuilder builder) {
        return pact(builder, "a membership closure approval", MembershipEvents.CLOSURE_APPROVED,
                new PactDslJsonBody().stringType("closureId", "closure-1"));
    }

    @Pact(provider = LENDINGS, consumer = "reader_closure_refused-consumer")
    V4Pact closureRefused(MessagePactBuilder builder) {
        return pact(builder, "a membership closure refusal", MembershipEvents.CLOSURE_REFUSED,
                new PactDslJsonBody().stringType("closureId", "closure-1").stringType("reason",
                        "Reader has active lendings"));
    }

    @Pact(provider = USERS, consumer = "reader_account_disabled-consumer")
    V4Pact accountDisabled(MessagePactBuilder builder) {
        return pact(builder, "a reader account disabled answer", ReaderAccountEvents.ACCOUNT_DISABLED,
                new PactDslJsonBody().stringType("closureId", "closure-1"));
    }

    @Test
    @PactTestFor(providerName = LENDINGS, pactMethod = "closureApproved", providerType = ProviderType.ASYNCH, pactVersion = PactSpecVersion.V4)
    void readsClosureApproval(List<V4Interaction.AsynchronousMessage> messages) {
        listener.receive(received(messages, MembershipEvents.CLOSURE_APPROVED));

        verify(service).approveClosure("closure-1");
    }

    @Test
    @PactTestFor(providerName = LENDINGS, pactMethod = "closureRefused", providerType = ProviderType.ASYNCH, pactVersion = PactSpecVersion.V4)
    void readsClosureRefusal(List<V4Interaction.AsynchronousMessage> messages) {
        listener.receive(received(messages, MembershipEvents.CLOSURE_REFUSED));

        verify(service).refuseClosure("closure-1", "Reader has active lendings");
    }

    @Test
    @PactTestFor(providerName = USERS, pactMethod = "accountDisabled", providerType = ProviderType.ASYNCH, pactVersion = PactSpecVersion.V4)
    void readsAccountDisabled(List<V4Interaction.AsynchronousMessage> messages) {
        listener.receive(received(messages, ReaderAccountEvents.ACCOUNT_DISABLED));

        verify(service).completeClosure("closure-1");
    }

    private static V4Pact pact(MessagePactBuilder builder, String description, String routingKey, PactDslJsonBody body) {
        return builder.expectsToReceive(description)
                .withMetadata(Map.of("Content-Type", "application/json", "routingKey", routingKey)).withContent(body)
                .toPact();
    }

    private static Message received(List<V4Interaction.AsynchronousMessage> messages, String routingKey) {
        assertEquals(1, messages.size());
        final MessageProperties properties = new MessageProperties();
        properties.setReceivedRoutingKey(routingKey);
        return new Message(messages.get(0).getContents().getContents().valueAsString().getBytes(StandardCharsets.UTF_8),
                properties);
    }
}
