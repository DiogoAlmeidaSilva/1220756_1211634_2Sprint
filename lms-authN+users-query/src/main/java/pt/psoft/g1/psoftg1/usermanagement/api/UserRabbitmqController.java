package pt.psoft.g1.psoftg1.usermanagement.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.InvalidDataAccessApiUsageException;
import org.springframework.stereotype.Component;
import pt.psoft.g1.psoftg1.shared.model.UserEvents;
import pt.psoft.g1.psoftg1.usermanagement.services.UserProjection;

import java.io.IOException;

/**
 * Receives the events of lms-authN+users-command.
 */
@Component
@RequiredArgsConstructor
public class UserRabbitmqController {

    public static final String ID = "replica-events";
    private static final Logger LOGGER = LoggerFactory.getLogger(UserRabbitmqController.class);

    private final UserProjection userProjection;
    private final ObjectMapper objectMapper;

    // started by ReplicaStarter, after the users of the command side are copied
    @RabbitListener(id = ID, queues = "#{replicaQueue.name}", autoStartup = "false")
    public void receiveUserEvent(final Message msg) {
        final String event = msg.getMessageProperties().getReceivedRoutingKey();
        try {
            switch (event) {
            case UserEvents.USER_CREATED, UserEvents.USER_UPDATED, UserEvents.USER_DELETED ->
                userProjection.apply(read(msg));
            default -> throw new IllegalArgumentException("Unknown event type " + event);
            }
        } catch (final IOException | IllegalArgumentException | InvalidDataAccessApiUsageException
                | DataIntegrityViolationException ex) {
            LOGGER.error("Invalid {} event sent to the dead letter queue: {}", event, ex.getMessage());
            throw new AmqpRejectAndDontRequeueException("Invalid " + event + " event", ex);
        }
        // any other failure, such as the database being unavailable, puts the event back in the queue
    }

    private UserViewAMQP read(final Message msg) throws IOException {
        final UserViewAMQP user = objectMapper.readValue(msg.getBody(), UserViewAMQP.class);
        if (user == null || user.id() == null) {
            throw new IllegalArgumentException("The event has no user");
        }
        return user;
    }
}
