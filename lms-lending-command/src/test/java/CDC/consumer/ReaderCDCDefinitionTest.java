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
import org.mockito.ArgumentCaptor;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import pt.psoft.g1.psoftg1.readermanagement.api.ReaderViewAMQP;
import pt.psoft.g1.psoftg1.replication.LendingReplicationService;
import pt.psoft.g1.psoftg1.replication.ReplicaEventsListener;
import pt.psoft.g1.psoftg1.replication.seed.QueueBarrier;
import pt.psoft.g1.psoftg1.shared.model.ReaderEvents;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

/**
 * What this service needs from the reader events. The contract is only written to target/pacts if the
 * real listener can read the messages. When it changes, copy it to lms-reader-command/src/test/resources/pacts,
 * where ReaderProducerCDCIT checks it.
 */
@PactConsumerTest
class ReaderCDCDefinitionTest {
    private static final String PROVIDER = "reader_details_event-producer";

    @Pact(provider = PROVIDER, consumer = "lending_command_reader-consumer")
    V4Pact readerEvents(MessagePactBuilder builder) {
        return builder.expectsToReceive("a reader created event").withMetadata(metadata(ReaderEvents.READER_CREATED))
                .withContent(reader())
                .expectsToReceive("a reader updated event").withMetadata(metadata(ReaderEvents.READER_UPDATED))
                .withContent(reader())
                .toPact();
    }

    @Test
    @PactTestFor(providerName = PROVIDER, pactMethod = "readerEvents", providerType = ProviderType.ASYNCH, pactVersion = PactSpecVersion.V4)
    void readsReaderEvents(List<V4Interaction.AsynchronousMessage> messages) {
        final LendingReplicationService service = mock(LendingReplicationService.class);
        final ReplicaEventsListener listener = new ReplicaEventsListener(service, mock(QueueBarrier.class));

        messages.forEach(message -> listener.receive(received(message)));

        final ArgumentCaptor<ReaderViewAMQP> events = ArgumentCaptor.forClass(ReaderViewAMQP.class);
        verify(service, times(2)).apply(events.capture());
        final ReaderViewAMQP expected = new ReaderViewAMQP("2026/1", "ana@mail.com", 1L, 1767000000000L, "replica");
        assertEquals(List.of(expected, expected), events.getAllValues());
    }

    private static PactDslJsonBody reader() {
        return new PactDslJsonBody().stringType("readerNumber", "2026/1").stringType("username", "ana@mail.com")
                .integerType("version", 1L)
                .integerType("modifiedAt", 1767000000000L).stringType("modifiedBy", "replica");
    }

    private static Map<String, Object> metadata(String routingKey) {
        return Map.of("Content-Type", "application/json", "routingKey", routingKey);
    }

    /** The routing key comes from the contract, as the producer has to use the one that the listener expects. */
    private static Message received(V4Interaction.AsynchronousMessage message) {
        final MessageProperties properties = new MessageProperties();
        properties.setReceivedRoutingKey((String) message.getContents().getMetadata().get("routingKey"));
        return new Message(message.getContents().getContents().valueAsString().getBytes(StandardCharsets.UTF_8),
                properties);
    }
}
