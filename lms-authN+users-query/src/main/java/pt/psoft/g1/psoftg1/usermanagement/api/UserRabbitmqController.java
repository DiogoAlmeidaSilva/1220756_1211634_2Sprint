package pt.psoft.g1.psoftg1.usermanagement.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import pt.psoft.g1.psoftg1.shared.model.UserEvents;
import pt.psoft.g1.psoftg1.usermanagement.services.UserProjection;

import java.io.IOException;

/**
 * Receives the events of lms-authN+users-command. If handling one fails it is retried (see application.properties).
 */
@Component
@RequiredArgsConstructor
public class UserRabbitmqController {

    public static final String ID = "user-events";
    private static final Logger LOGGER = LoggerFactory.getLogger(UserRabbitmqController.class);

    private final UserProjection userProjection;
    private final ObjectMapper objectMapper;

    @RabbitListener(id = ID, queues = "${users.query.queue}")
    public void receiveUserEvent(final Message msg) throws IOException {
        final String event = msg.getMessageProperties().getReceivedRoutingKey();
        final UserViewAMQP user = objectMapper.readValue(msg.getBody(), UserViewAMQP.class);

        switch (event) {
        case UserEvents.USER_CREATED, UserEvents.USER_UPDATED, UserEvents.USER_DELETED -> userProjection.apply(user);
        default -> LOGGER.warn("Unknown user event {}", event);
        }
    }
}
