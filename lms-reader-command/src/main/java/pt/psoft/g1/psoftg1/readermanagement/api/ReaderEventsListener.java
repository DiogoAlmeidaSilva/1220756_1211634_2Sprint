package pt.psoft.g1.psoftg1.readermanagement.api;

import org.springframework.dao.DataIntegrityViolationException;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import pt.psoft.g1.psoftg1.genremanagement.api.GenreMergedAMQP;
import pt.psoft.g1.psoftg1.genremanagement.services.GenreMergeService;
import pt.psoft.g1.psoftg1.readermanagement.services.MembershipService;
import pt.psoft.g1.psoftg1.readermanagement.services.ReaderAccountService;
import pt.psoft.g1.psoftg1.replication.ReaderReplicationService;
import pt.psoft.g1.psoftg1.replication.seed.QueueBarrier;
import pt.psoft.g1.psoftg1.shared.model.GenreEvents;
import pt.psoft.g1.psoftg1.shared.model.MembershipEvents;
import pt.psoft.g1.psoftg1.shared.model.ReaderAccountEvents;
import pt.psoft.g1.psoftg1.shared.model.ReaderEvents;

import java.nio.charset.StandardCharsets;

@RequiredArgsConstructor
public class ReaderEventsListener {
    public static final String ID = "replica-events";
    private static final Logger LOGGER = LoggerFactory.getLogger(ReaderEventsListener.class);

    private final ReaderReplicationService replicationService;
    private final GenreMergeService genreMergeService;
    private final ReaderAccountService accountService;
    private final MembershipService membershipService;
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
            try {
                apply(type, json);
            } catch (DataIntegrityViolationException e) {
                // The seed can have stored the same reader or genre, so the event is tried again once
                apply(type, json);
            }
        } catch (JsonProcessingException | IllegalArgumentException | DataIntegrityViolationException e) {
            throw reject(type, e);
        }
    }

    private void apply(String type, String json) throws JsonProcessingException {
        switch (type) {
            case ReaderEvents.READER_CREATED, ReaderEvents.READER_UPDATED ->
                    replicationService.apply(objectMapper.readValue(json, ReaderViewAMQP.class));
            case GenreEvents.GENRE_MERGED ->
                    genreMergeService.apply(objectMapper.readValue(json, GenreMergedAMQP.class));
            case ReaderAccountEvents.ACCOUNT_CREATED ->
                    accountService.confirm(objectMapper.readValue(json, ReaderAccountResultAMQP.class).userId());
            case ReaderAccountEvents.ACCOUNT_REJECTED -> {
                final ReaderAccountResultAMQP result = objectMapper.readValue(json, ReaderAccountResultAMQP.class);
                accountService.reject(result.userId(), result.reason());
            }
            case MembershipEvents.CLOSURE_APPROVED -> membershipService.approveClosure(readResult(json).closureId());
            case MembershipEvents.CLOSURE_REFUSED -> {
                final MembershipClosureResultAMQP result = readResult(json);
                membershipService.refuseClosure(result.closureId(), result.reason());
            }
            case ReaderAccountEvents.ACCOUNT_DISABLED ->
                    membershipService.completeClosure(readResult(json).closureId());
            default -> throw new IllegalArgumentException("Unknown event type " + type);
        }
    }

    private MembershipClosureResultAMQP readResult(String json) throws JsonProcessingException {
        final MembershipClosureResultAMQP result = objectMapper.readValue(json, MembershipClosureResultAMQP.class);
        if (result.closureId() == null)
            throw new IllegalArgumentException("Missing closureId");
        return result;
    }

    private static AmqpRejectAndDontRequeueException reject(String type, Exception e) {
        LOGGER.error("Invalid {} event sent to the dead letter queue: {}", type, e.getMessage());
        return new AmqpRejectAndDontRequeueException("Invalid " + type + " event", e);
    }
}
