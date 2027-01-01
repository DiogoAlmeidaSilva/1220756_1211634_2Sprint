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
import pt.psoft.g1.psoftg1.bookmanagement.api.BookRabbitmqController;
import pt.psoft.g1.psoftg1.bookmanagement.api.LendingLostAMQP;
import pt.psoft.g1.psoftg1.replication.CatalogReplicationService;
import pt.psoft.g1.psoftg1.replication.seed.QueueBarrier;
import pt.psoft.g1.psoftg1.shared.model.LendingEvents;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/**
 * Writes to target/pacts what this service needs from the event, which lms-lending-command has to respect.
 */
@PactConsumerTest
class LendingLostCDCDefinitionTest {
    private static final UUID COPY = UUID.fromString("fdef7218-3f0a-4d3c-9b52-6a1f0c7f2e11");

    @Pact(provider = "lending_event-producer", consumer = "books_lending_lost-consumer")
    V4Pact lendingLost(MessagePactBuilder builder) {
        return builder.expectsToReceive("a lending lost event").withMetadata(Map.of("Content-Type", "application/json"))
                .withContent(new PactDslJsonBody().uuid("bookCopyId", COPY).stringType("isbn", "9789720706386")).toPact();
    }

    @Test
    @PactTestFor(providerName = "lending_event-producer", pactMethod = "lendingLost", providerType = ProviderType.ASYNCH, pactVersion = PactSpecVersion.V4)
    void readsTheEvent(List<V4Interaction.AsynchronousMessage> messages) {
        final CatalogReplicationService service = mock(CatalogReplicationService.class);
        final BookRabbitmqController listener = new BookRabbitmqController(service, mock(QueueBarrier.class));
        final MessageProperties properties = new MessageProperties();
        properties.setReceivedRoutingKey(LendingEvents.LENDING_LOST);

        listener.receive(new Message(messages.get(0).contentsAsString().getBytes(StandardCharsets.UTF_8), properties));

        verify(service).apply(new LendingLostAMQP(COPY, "9789720706386"));
    }
}
