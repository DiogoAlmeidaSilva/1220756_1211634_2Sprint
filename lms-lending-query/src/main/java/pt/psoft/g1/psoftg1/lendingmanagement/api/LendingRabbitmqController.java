package pt.psoft.g1.psoftg1.lendingmanagement.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import pt.psoft.g1.psoftg1.lendingmanagement.services.LendingProjection;
import pt.psoft.g1.psoftg1.shared.model.BookEvents;
import pt.psoft.g1.psoftg1.shared.model.LendingEvents;
import pt.psoft.g1.psoftg1.shared.model.ReaderEvents;

import java.io.IOException;

/**
 * Receives the events with which the read model is updated.
 */
@Component
@RequiredArgsConstructor
public class LendingRabbitmqController {
    public static final String ID = "lending-events";
    private static final Logger LOGGER = LoggerFactory.getLogger(LendingRabbitmqController.class);

    private final LendingProjection lendingProjection;
    private final ObjectMapper objectMapper;

    @RabbitListener(id = ID, queues = "#{lendingsQueue.name}")
    public void receive(final Message msg) {
        final String event = msg.getMessageProperties().getReceivedRoutingKey();
        try {
            switch (event) {
            case LendingEvents.LENDING_CREATED, LendingEvents.LENDING_RETURNED, LendingEvents.LENDING_LOST ->
                lendingProjection.apply(objectMapper.readValue(msg.getBody(), LendingViewAMQP.class));
            case BookEvents.BOOK_CREATED, BookEvents.BOOK_UPDATED ->
                lendingProjection.apply(objectMapper.readValue(msg.getBody(), BookViewAMQP.class));
            case ReaderEvents.READER_CREATED, ReaderEvents.READER_UPDATED ->
                lendingProjection.apply(objectMapper.readValue(msg.getBody(), ReaderViewAMQP.class));
            default -> throw new IllegalArgumentException("Unknown event type " + event);
            }
        } catch (IOException | IllegalArgumentException ex) {
            LOGGER.error("Invalid {} event sent to the dead letter queue: {}", event, ex.getMessage());
            throw new AmqpRejectAndDontRequeueException("Invalid " + event + " event", ex);
        }
        // any other failure, such as a database error, puts the event back in the queue
    }
}
