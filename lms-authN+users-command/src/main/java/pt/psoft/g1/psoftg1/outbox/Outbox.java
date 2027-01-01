package pt.psoft.g1.psoftg1.outbox;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Stores the events in the same transaction as the change that caused them. They are sent later by {@link OutboxRelay}.
 */
@Service
@RequiredArgsConstructor
public class Outbox {
    private final OutboxRepository outboxRepository;
    private final ObjectMapper objectMapper;

    @Transactional(propagation = Propagation.MANDATORY)
    public void add(String type, Object event) {
        try {
            outboxRepository.save(new OutboxEvent(type, objectMapper.writeValueAsString(event)));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Could not serialize " + type + " event", e);
        }
    }
}
