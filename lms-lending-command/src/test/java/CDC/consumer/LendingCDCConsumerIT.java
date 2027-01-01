package CDC.consumer;

import au.com.dius.pact.core.model.DefaultPactReader;
import au.com.dius.pact.core.model.messaging.Message;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.amqp.core.MessageProperties;
import pt.psoft.g1.psoftg1.bookmanagement.api.BookViewAMQP;
import pt.psoft.g1.psoftg1.lendingmanagement.api.LendingViewAMQP;
import pt.psoft.g1.psoftg1.replication.LendingReplicationService;
import pt.psoft.g1.psoftg1.replication.ReplicaEventsListener;
import pt.psoft.g1.psoftg1.replication.seed.QueueBarrier;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class LendingCDCConsumerIT {
    private final LendingReplicationService service = mock(LendingReplicationService.class);
    private final ReplicaEventsListener listener = new ReplicaEventsListener(service, mock(QueueBarrier.class));

    @ParameterizedTest
    @CsvSource({ "lending_book_created-consumer,BOOK_CREATED", "lending_book_updated-consumer,BOOK_UPDATED" })
    void readsBookEvents(String consumer, String type) {
        receive(consumer + "-book_event-producer.json", type);
        verify(service).apply(argThat((BookViewAMQP event) -> "6475803429671".equals(event.getIsbn())));
    }

    @ParameterizedTest
    @CsvSource({ "lending_created-consumer,LENDING_CREATED", "lending_returned-consumer,LENDING_RETURNED",
            "lending_lost-consumer,LENDING_LOST" })
    void readsLendingEvents(String consumer, String type) {
        receive(consumer + "-lending_event-producer.json", type);
        verify(service).apply(argThat((LendingViewAMQP event) -> "2026/1".equals(event.getLendingNumber())));
    }

    private void receive(String pactFile, String type) {
        final List<Message> messages = DefaultPactReader.INSTANCE.loadPact(new File("target/pacts/" + pactFile))
                .asMessagePact().get().getMessages();
        assertEquals(1, messages.size());
        final MessageProperties properties = new MessageProperties();
        properties.setReceivedRoutingKey(type);
        listener.receive(new org.springframework.amqp.core.Message(
                messages.get(0).contentsAsString().getBytes(StandardCharsets.UTF_8), properties));
    }
}
