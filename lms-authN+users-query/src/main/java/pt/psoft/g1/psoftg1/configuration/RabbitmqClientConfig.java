package pt.psoft.g1.psoftg1.configuration;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import pt.psoft.g1.psoftg1.replication.ReplicaIdentity;
import pt.psoft.g1.psoftg1.shared.model.UserEvents;

import java.time.Duration;

/**
 * Each instance has its own database and its own queue. The queue is durable, so that the events sent while the instance
 * is down are handled when it is back. Its name has the id stored in the database of the instance, so any number of
 * instances can run with the same configuration.
 */
@Configuration
public class RabbitmqClientConfig {
    private static final String DEAD_LETTER_QUEUE = UserEvents.EXCHANGE + ".dlq";
    private static final int UNUSED_QUEUE_EXPIRATION_MS = (int) Duration.ofDays(7).toMillis();

    @Bean
    public DirectExchange direct() {
        return new DirectExchange(UserEvents.EXCHANGE);
    }

    @Bean
    public Queue replicaQueue(final ReplicaIdentity replica) {
        return QueueBuilder.durable(UserEvents.EXCHANGE + ".query." + replica.getId()).deadLetterExchange("")
                .deadLetterRoutingKey(DEAD_LETTER_QUEUE).singleActiveConsumer().expires(UNUSED_QUEUE_EXPIRATION_MS)
                .build();
    }

    // events that cannot be handled, of all the instances
    @Bean
    public Queue deadLetterQueue() {
        return QueueBuilder.durable(DEAD_LETTER_QUEUE).build();
    }

    @Bean
    public Declarables userBindings(final DirectExchange direct, final Queue replicaQueue) {
        return new Declarables(bind(replicaQueue, direct, UserEvents.USER_CREATED),
                bind(replicaQueue, direct, UserEvents.USER_UPDATED),
                bind(replicaQueue, direct, UserEvents.USER_DELETED));
    }

    private static Binding bind(final Queue queue, final DirectExchange exchange, final String event) {
        return BindingBuilder.bind(queue).to(exchange).with(event);
    }
}
