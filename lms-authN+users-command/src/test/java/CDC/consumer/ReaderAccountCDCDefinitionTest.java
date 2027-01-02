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
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import pt.psoft.g1.psoftg1.shared.model.ReaderAccountEvents;
import pt.psoft.g1.psoftg1.usermanagement.api.ReaderAccountRabbitmqController;
import pt.psoft.g1.psoftg1.usermanagement.services.DisableReaderAccountCommand;
import pt.psoft.g1.psoftg1.usermanagement.services.UserCommandService;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/**
 * What this service needs from the request of lms-reader-command to disable an account. The contract is only written to
 * target/pacts if the real listener can read the message. When it changes, copy it to
 * lms-reader-command/src/test/resources/pacts, where MembershipProducerCDCIT checks it.
 */
@PactConsumerTest
class ReaderAccountCDCDefinitionTest {
    private static final String PROVIDER = "reader_event-producer";

    @Pact(provider = PROVIDER, consumer = "user_account_disable-consumer")
    V4Pact disableRequested(MessagePactBuilder builder) {
        return builder.expectsToReceive("a reader account disable request")
                .withMetadata(Map.of("Content-Type", "application/json", "routingKey",
                        ReaderAccountEvents.ACCOUNT_DISABLE_REQUESTED))
                .withContent(new PactDslJsonBody().stringType("closureId", "closure-1").integerType("accountId", 7L)
                        .stringType("username", "ana@mail.com"))
                .toPact();
    }

    @Test
    @PactTestFor(providerName = PROVIDER, pactMethod = "disableRequested", providerType = ProviderType.ASYNCH, pactVersion = PactSpecVersion.V4)
    void readsDisableRequest(List<V4Interaction.AsynchronousMessage> messages) {
        final UserCommandService service = mock(UserCommandService.class);

        new ReaderAccountRabbitmqController(service, new ObjectMapper())
                .receiveAccountRequest(received(messages, ReaderAccountEvents.ACCOUNT_DISABLE_REQUESTED));

        verify(service).disableReaderAccount(new DisableReaderAccountCommand("closure-1", 7L, "ana@mail.com"));
    }

    private static Message received(List<V4Interaction.AsynchronousMessage> messages, String routingKey) {
        assertEquals(1, messages.size());
        final MessageProperties properties = new MessageProperties();
        properties.setReceivedRoutingKey(routingKey);
        return new Message(messages.get(0).getContents().getContents().valueAsString().getBytes(StandardCharsets.UTF_8),
                properties);
    }
}
