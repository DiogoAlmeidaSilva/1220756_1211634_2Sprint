package pt.psoft.g1.psoftg1.genremanagement.api;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.dao.DataIntegrityViolationException;
import pt.psoft.g1.psoftg1.genremanagement.services.GenreMergeService;

import java.nio.charset.StandardCharsets;

/**
 * Receives the merges made in lms-books-command. The queue is shared and only one replica reads it at a time. The others
 * receive the changed readers, and then the merge, from that replica.
 */
@RequiredArgsConstructor
public class GenreMergeListener {
    public static final String ID = "genre-merges";
    private static final Logger LOGGER = LoggerFactory.getLogger(GenreMergeListener.class);

    private final GenreMergeService genreMergeService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @RabbitListener(id = ID, queues = "#{genreMergesQueue.name}", autoStartup = "false")
    public void receive(Message message) {
        final String json = new String(message.getBody(), StandardCharsets.UTF_8);
        try {
            final GenreMergedAMQP merge = objectMapper.readValue(json, GenreMergedAMQP.class);
            try {
                genreMergeService.applyAndPublish(merge);
            } catch (DataIntegrityViolationException e) {
                // Another transaction can have stored the same genre, so the merge is tried again once. It cannot be
                // tried forever, because the next merges wait for it
                genreMergeService.applyAndPublish(merge);
            }
        } catch (JsonProcessingException | IllegalArgumentException | DataIntegrityViolationException e) {
            throw reject(e);
        }
        // any other failure, such as a lost connection to the database, puts the merge back in the queue
    }

    private static AmqpRejectAndDontRequeueException reject(Exception e) {
        LOGGER.error("Invalid genre merge sent to the dead letter queue: {}", e.getMessage());
        return new AmqpRejectAndDontRequeueException("Invalid genre merge", e);
    }
}
