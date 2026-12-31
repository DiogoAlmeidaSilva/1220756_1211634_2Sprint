package pt.psoft.g1.psoftg1.replication.seed;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.core.AmqpAdmin;
import org.springframework.amqp.core.QueueInformation;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import pt.psoft.g1.psoftg1.shared.model.UserEvents;
import pt.psoft.g1.psoftg1.usermanagement.services.UserProjection;

/**
 * Copies the users that already exist in lms-authN+users-command
 */
@Component
@RequiredArgsConstructor
public class SeedClient {
    private final RabbitTemplate rabbitTemplate;
    private final AmqpAdmin amqpAdmin;
    private final UserProjection userProjection;
    private final ObjectMapper objectMapper;

    public boolean isAnyCommandReady() {
        final QueueInformation information = amqpAdmin.getQueueInfo(UserEvents.SEED_QUEUE);
        return information != null && information.getConsumerCount() > 0;
    }

    public void copyEverything() {
        SeedPage page;
        long after = 0;
        do {
            page = request(new SeedRequest(after));
            page.users().forEach(userProjection::apply);
            if (!page.last()) {
                after = page.users().getLast().id();
            }
        } while (!page.last());
    }

    private SeedPage request(final SeedRequest request) {
        try {
            final Object answer = rabbitTemplate.convertSendAndReceive("", UserEvents.SEED_QUEUE,
                    objectMapper.writeValueAsString(request));
            if (answer == null) {
                throw new IllegalStateException("The seed request was not answered in time");
            }
            return objectMapper.readValue(answer.toString(), SeedPage.class);
        } catch (final JsonProcessingException ex) {
            throw new IllegalStateException("Invalid seed message", ex);
        }
    }
}
