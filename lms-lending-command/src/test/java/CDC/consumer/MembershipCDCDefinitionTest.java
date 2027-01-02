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
import pt.psoft.g1.psoftg1.readermanagement.api.MembershipAMQP;
import pt.psoft.g1.psoftg1.readermanagement.api.MembershipClosureListener;
import pt.psoft.g1.psoftg1.readermanagement.api.MembershipClosureRequestAMQP;
import pt.psoft.g1.psoftg1.readermanagement.services.MembershipClosureService;
import pt.psoft.g1.psoftg1.shared.model.MembershipEvents;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/**
 * What this service needs from the request of lms-reader-command to close a membership. The contract is only written to
 * target/pacts if the real listener can read the message. When it changes, copy it to
 * lms-reader-command/src/test/resources/pacts, where MembershipProducerCDCIT checks it.
 */
@PactConsumerTest
class MembershipCDCDefinitionTest {
    private static final String PROVIDER = "reader_event-producer";

    @Pact(provider = PROVIDER, consumer = "lending_membership_closure-consumer")
    V4Pact closureRequested(MessagePactBuilder builder) {
        final PactDslJsonBody body = new PactDslJsonBody().stringType("closureId", "closure-1")
                .stringType("readerNumber", "2026/1").stringType("username", "ana@mail.com");
        // the status is compared by its value, because any other one than ACTIVE blocks the lendings
        body.object("membership").stringValue("status", "CLOSING").integerType("version", 1L)
                .integerType("modifiedAt", 1767000000000L).stringType("modifiedBy", "readers-replica").closeObject();
        return builder.expectsToReceive("a membership closure request")
                .withMetadata(
                        Map.of("Content-Type", "application/json", "routingKey", MembershipEvents.CLOSURE_REQUESTED))
                .withContent(body).toPact();
    }

    @Test
    @PactTestFor(providerName = PROVIDER, pactMethod = "closureRequested", providerType = ProviderType.ASYNCH, pactVersion = PactSpecVersion.V4)
    void readsClosureRequest(List<V4Interaction.AsynchronousMessage> messages) {
        final MembershipClosureService service = mock(MembershipClosureService.class);

        assertEquals(1, messages.size());
        final String json = messages.get(0).getContents().getContents().valueAsString();
        new MembershipClosureListener(service)
                .receive(new Message(json.getBytes(StandardCharsets.UTF_8), new MessageProperties()));

        verify(service).receive(new MembershipClosureRequestAMQP("closure-1", "2026/1", "ana@mail.com",
                new MembershipAMQP("CLOSING", 1L, 1767000000000L, "readers-replica")));
    }
}
