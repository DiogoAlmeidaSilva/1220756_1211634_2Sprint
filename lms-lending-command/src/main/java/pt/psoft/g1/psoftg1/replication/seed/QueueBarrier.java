package pt.psoft.g1.psoftg1.replication.seed;

import lombok.RequiredArgsConstructor;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

@RequiredArgsConstructor
public class QueueBarrier {
    public static final String MESSAGE_TYPE = "SEED_BARRIER";
    private static final long TIMEOUT_SECONDS = 10;

    private final RabbitTemplate rabbitTemplate;
    private final Queue replicaQueue;
    private final Map<String, CountDownLatch> waiting = new ConcurrentHashMap<>();

    public void await() {
        final String id = UUID.randomUUID().toString();
        final CountDownLatch latch = new CountDownLatch(1);
        waiting.put(id, latch);
        try {
            rabbitTemplate.send("", replicaQueue.getName(),
                    MessageBuilder.withBody(new byte[0]).setType(MESSAGE_TYPE).setMessageId(id).build());
            if (!latch.await(TIMEOUT_SECONDS, TimeUnit.SECONDS))
                throw new IllegalStateException("The queue of this replica still has events to read");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while reading the queue of this replica", e);
        } finally {
            waiting.remove(id);
        }
    }

    public void reached(String id) {
        final CountDownLatch latch = waiting.get(id);
        if (latch != null)
            latch.countDown();
    }
}
