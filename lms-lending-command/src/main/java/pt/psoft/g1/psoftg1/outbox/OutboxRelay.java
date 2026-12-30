package pt.psoft.g1.psoftg1.outbox;

import lombok.RequiredArgsConstructor;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pt.psoft.g1.psoftg1.shared.model.LendingEvents;

import java.nio.charset.StandardCharsets;
import java.util.List;

@Service
@RequiredArgsConstructor
public class OutboxRelay {
    private static final long CONFIRM_TIMEOUT_MS = 5000;

    private final OutboxRepository outboxRepository;
    private final RabbitTemplate rabbitTemplate;

    @Transactional
    public int sendPending() {
        final List<OutboxEvent> pending = outboxRepository.findTop50ByOrderById();
        if (pending.isEmpty())
            return 0;

        rabbitTemplate.invoke(operations -> {
            pending.forEach(event -> operations.send(LendingEvents.EXCHANGE, event.getType(), toMessage(event)));
            operations.waitForConfirmsOrDie(CONFIRM_TIMEOUT_MS);
            return null;
        });
        outboxRepository.deleteAll(pending);
        return pending.size();
    }

    private static Message toMessage(OutboxEvent event) {
        return MessageBuilder.withBody(event.getPayload().getBytes(StandardCharsets.UTF_8))
                .setContentType(MessageProperties.CONTENT_TYPE_JSON)
                .setMessageId(event.getMessageId())
                .build();
    }
}
