package pt.psoft.g1.psoftg1.usermanagement.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import pt.psoft.g1.psoftg1.replication.seed.QueueBarrier;
import pt.psoft.g1.psoftg1.shared.model.UserEvents;
import pt.psoft.g1.psoftg1.usermanagement.services.UserReplicationService;

import java.io.IOException;

@Component
@RequiredArgsConstructor
public class UserRabbitmqController {
    public static final String ID = "replica-events";
    private static final Logger LOGGER = LoggerFactory.getLogger(UserRabbitmqController.class);

    private final UserReplicationService userReplicationService;
    private final QueueBarrier barrier;
    private final ObjectMapper objectMapper;

    // started by ReplicaStarter, after the data of the other replicas is copied.
    // this replica also receives its own events, which are ignored because they are not newer than what it has
    @RabbitListener(id = ID, queues = "#{replicaQueue.name}", autoStartup = "false")
    public void receiveUserEvent(final Message msg) {
        if (QueueBarrier.MESSAGE_TYPE.equals(msg.getMessageProperties().getType())) {
            barrier.reached(msg.getMessageProperties().getMessageId());
            return;
        }

        final String event = msg.getMessageProperties().getReceivedRoutingKey();
        try {
            switch (event) {
            case UserEvents.USER_CREATED, UserEvents.USER_UPDATED, UserEvents.USER_DELETED ->
                userReplicationService.apply(objectMapper.readValue(msg.getBody(), UserViewAMQP.class));
            default -> throw new IllegalArgumentException("Unknown event type " + event);
            }
        } catch (IOException | IllegalArgumentException ex) {
            LOGGER.error("Invalid {} event sent to the dead letter queue: {}", event, ex.getMessage());
            throw new AmqpRejectAndDontRequeueException("Invalid " + event + " event", ex);
        }
        // any other failure, such as a database error, puts the event back in the queue
    }
}
