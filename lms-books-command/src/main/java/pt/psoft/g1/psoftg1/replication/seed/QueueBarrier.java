package pt.psoft.g1.psoftg1.replication.seed;

import lombok.RequiredArgsConstructor;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

@RequiredArgsConstructor
public class QueueBarrier {
    public static final String MESSAGE_TYPE = "SEED_BARRIER";
    private static final long TIMEOUT_SECONDS = 5;

    private final RabbitTemplate rabbitTemplate;
    private final Queue replicaQueue;
    private final Map<String, CountDownLatch> copies = new ConcurrentHashMap<>();

    public boolean isPassedBy(String copyId) {
        if (copies.putIfAbsent(copyId, new CountDownLatch(1)) == null)
            sendToOwnQueue(copyId);
        try {
            return copies.get(copyId).await(TIMEOUT_SECONDS, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    public void reached(String copyId) {
        final CountDownLatch latch = copies.get(copyId);
        if (latch != null)
            latch.countDown();
    }

    private void sendToOwnQueue(String copyId) {
        try {
            rabbitTemplate.send("", replicaQueue.getName(),
                    MessageBuilder.withBody(new byte[0]).setType(MESSAGE_TYPE).setMessageId(copyId).build());
        } catch (AmqpException e) {
            copies.remove(copyId);
            throw e;
        }
    }
}
