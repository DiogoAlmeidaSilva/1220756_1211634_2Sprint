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
import com.fasterxml.jackson.databind.ObjectMapper;
import pt.psoft.g1.psoftg1.lendingmanagement.api.LendingRabbitmqController;
import pt.psoft.g1.psoftg1.lendingmanagement.api.LendingViewAMQP;
import pt.psoft.g1.psoftg1.lendingmanagement.services.LendingProjection;
import pt.psoft.g1.psoftg1.shared.model.LendingEvents;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/**
 * Writes to target/pacts what this service needs from the event, which lms-lending-command has to respect.
 */
@PactConsumerTest
class LendingLostCDCDefinitionTest {
    private static final UUID COPY = UUID.fromString("fdef7218-3f0a-4d3c-9b52-6a1f0c7f2e11");

    @Pact(provider = "lending_event-producer", consumer = "query_lending_lost-consumer")
    V4Pact lendingLost(MessagePactBuilder builder) {
        return builder.expectsToReceive("a lending lost event").withMetadata(Map.of("Content-Type", "application/json"))
                .withContent(new PactDslJsonBody().stringType("lendingNumber", "2026/1")
                        .stringType("isbn", "9789720706386").stringType("bookTitle", "title")
                        .stringType("readerNumber", "2026/1").stringType("readerUsername", "manuel@gmail.com")
                        .stringMatcher("startDate", "\\d{4}-\\d{2}-\\d{2}", "2026-01-01")
                        .stringMatcher("limitDate", "\\d{4}-\\d{2}-\\d{2}", "2026-01-16")
                        .stringValue("status", "LOST").uuid("bookCopyId", COPY)
                        .stringMatcher("lostDate", "\\d{4}-\\d{2}-\\d{2}", "2026-01-10")
                        .integerType("fineValuePerDayInCents", 200).integerType("version", 1)).toPact();
    }

    @Test
    @PactTestFor(providerName = "lending_event-producer", pactMethod = "lendingLost", providerType = ProviderType.ASYNCH, pactVersion = PactSpecVersion.V4)
    void readsTheEvent(List<V4Interaction.AsynchronousMessage> messages) {
        final LendingProjection projection = mock(LendingProjection.class);
        final LendingRabbitmqController listener = new LendingRabbitmqController(projection, new ObjectMapper());
        final MessageProperties properties = new MessageProperties();
        properties.setReceivedRoutingKey(LendingEvents.LENDING_LOST);

        listener.receive(new Message(messages.get(0).contentsAsString().getBytes(StandardCharsets.UTF_8), properties));

        verify(projection).apply(argThat((LendingViewAMQP event) -> "LOST".equals(event.getStatus())
                && COPY.toString().equals(event.getBookCopyId()) && "2026-01-10".equals(event.getLostDate())));
    }
}
