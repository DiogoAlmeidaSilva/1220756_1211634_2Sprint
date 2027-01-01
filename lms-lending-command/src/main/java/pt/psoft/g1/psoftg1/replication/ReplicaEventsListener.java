package pt.psoft.g1.psoftg1.replication;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import pt.psoft.g1.psoftg1.bookmanagement.api.BookViewAMQP;
import pt.psoft.g1.psoftg1.lendingmanagement.api.LendingViewAMQP;
import pt.psoft.g1.psoftg1.readermanagement.api.ReaderViewAMQP;
import pt.psoft.g1.psoftg1.replication.seed.QueueBarrier;
import pt.psoft.g1.psoftg1.shared.model.BookEvents;
import pt.psoft.g1.psoftg1.shared.model.LendingEvents;
import pt.psoft.g1.psoftg1.shared.model.ReaderEvents;

import java.nio.charset.StandardCharsets;

@RequiredArgsConstructor
public class ReplicaEventsListener {
    public static final String ID = "replica-events";
    private static final Logger LOGGER = LoggerFactory.getLogger(ReplicaEventsListener.class);

    private final LendingReplicationService replicationService;
    private final QueueBarrier barrier;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @RabbitListener(id = ID, queues = "#{replicaQueue.name}", autoStartup = "false")
    public void receive(Message message) {
        if (QueueBarrier.MESSAGE_TYPE.equals(message.getMessageProperties().getType())) {
            barrier.reached(message.getMessageProperties().getMessageId());
            return;
        }

        final String type = message.getMessageProperties().getReceivedRoutingKey();
        final String json = new String(message.getBody(), StandardCharsets.UTF_8);
        try {
            switch (type) {
                case LendingEvents.LENDING_CREATED, LendingEvents.LENDING_RETURNED, LendingEvents.LENDING_LOST ->
                        replicationService.apply(objectMapper.readValue(json, LendingViewAMQP.class));
                case BookEvents.BOOK_CREATED, BookEvents.BOOK_UPDATED ->
                        replicationService.apply(objectMapper.readValue(json, BookViewAMQP.class));
                case ReaderEvents.READER_CREATED, ReaderEvents.READER_UPDATED ->
                        replicationService.apply(objectMapper.readValue(json, ReaderViewAMQP.class));
                default -> throw new IllegalArgumentException("Unknown event type " + type);
            }
        } catch (JsonProcessingException | IllegalArgumentException e) {
            LOGGER.error("Invalid {} event sent to the dead letter queue: {}", type, e.getMessage());
            throw new AmqpRejectAndDontRequeueException("Invalid " + type + " event", e);
        }
    }
}
