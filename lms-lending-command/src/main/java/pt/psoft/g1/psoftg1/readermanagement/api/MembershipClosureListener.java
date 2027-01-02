package pt.psoft.g1.psoftg1.readermanagement.api;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import pt.psoft.g1.psoftg1.readermanagement.services.MembershipClosureService;
import pt.psoft.g1.psoftg1.shared.model.MembershipEvents;

import java.nio.charset.StandardCharsets;

@RequiredArgsConstructor
public class MembershipClosureListener {
    public static final String ID = "membership-closures";
    private static final Logger LOGGER = LoggerFactory.getLogger(MembershipClosureListener.class);

    private final MembershipClosureService closureService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    // started by ReplicaStarter, so that the lendings of the other replicas are already known
    @RabbitListener(id = ID, queues = MembershipEvents.CLOSURES_QUEUE, autoStartup = "false")
    public void receive(Message message) {
        try {
            closureService.receive(objectMapper.readValue(new String(message.getBody(), StandardCharsets.UTF_8),
                    MembershipClosureRequestAMQP.class));
        } catch (JsonProcessingException | IllegalArgumentException e) {
            LOGGER.error("Invalid request to close a membership sent to the dead letter queue: {}", e.getMessage());
            throw new AmqpRejectAndDontRequeueException("Invalid request to close a membership", e);
        }
        // any other failure, such as a database error, puts the request back in the queue
    }
}
