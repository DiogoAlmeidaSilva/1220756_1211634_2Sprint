package pt.psoft.g1.psoftg1.usermanagement.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.ConstraintViolationException;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import pt.psoft.g1.psoftg1.exceptions.ConflictException;
import pt.psoft.g1.psoftg1.usermanagement.services.CreateReaderAccountCommand;
import pt.psoft.g1.psoftg1.usermanagement.services.UserCommandService;

import java.io.IOException;

@Component
@RequiredArgsConstructor
public class ReaderAccountRabbitmqController {
    public static final String ID = "reader-account-requests";
    private static final Logger LOGGER = LoggerFactory.getLogger(ReaderAccountRabbitmqController.class);

    private final UserCommandService userCommandService;
    private final ObjectMapper objectMapper;

    // started by ReplicaStarter, so that the usernames of the other replicas are already known.
    // the queue is shared, but only one replica reads it at a time, so two requests cannot take the same username
    @RabbitListener(id = ID, queues = "#{accountRequestsQueue.name}", autoStartup = "false")
    public void receiveAccountRequest(final Message msg) {
        final ReaderAccountRequestAMQP request = read(msg);
        try {
            userCommandService.createReaderAccount(new CreateReaderAccountCommand(request.userId(), request.username(),
                    request.passwordHash(), request.name()));
        } catch (ConflictException | IllegalArgumentException | ConstraintViolationException ex) {
            LOGGER.warn("Account of reader {} rejected: {}", request.userId(), ex.getMessage());
            userCommandService.rejectReaderAccount(request.userId(), ex.getMessage());
        }
        // any other failure, such as a database error, puts the request back in the queue
    }

    private ReaderAccountRequestAMQP read(final Message msg) {
        try {
            final ReaderAccountRequestAMQP request = objectMapper.readValue(msg.getBody(),
                    ReaderAccountRequestAMQP.class);
            if (request.userId() == null || request.username() == null || request.passwordHash() == null
                    || request.name() == null) {
                throw new AmqpRejectAndDontRequeueException("Incomplete reader account request");
            }
            return request;
        } catch (IOException ex) {
            LOGGER.error("Invalid reader account request sent to the dead letter queue: {}", ex.getMessage());
            throw new AmqpRejectAndDontRequeueException("Invalid reader account request", ex);
        }
    }
}
