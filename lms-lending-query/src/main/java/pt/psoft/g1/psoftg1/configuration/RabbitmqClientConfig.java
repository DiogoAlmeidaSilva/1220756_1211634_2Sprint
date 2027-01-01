package pt.psoft.g1.psoftg1.configuration;

import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import pt.psoft.g1.psoftg1.replication.ReplicaIdentity;
import pt.psoft.g1.psoftg1.shared.model.BookEvents;
import pt.psoft.g1.psoftg1.shared.model.LendingEvents;
import pt.psoft.g1.psoftg1.shared.model.ReaderEvents;

import java.time.Duration;

/**
 * Each instance has its own database and its own queue. The queue is durable, so that the events sent while the instance
 * is down are handled when it is back.
 */
@Configuration
public class RabbitmqClientConfig {
    private static final int UNUSED_QUEUE_EXPIRATION_MS = (int) Duration.ofDays(7).toMillis();

    @Bean
    public DirectExchange lendingsExchange() {
        return new DirectExchange(LendingEvents.EXCHANGE);
    }

    @Bean
    public DirectExchange booksExchange() {
        return new DirectExchange(BookEvents.EXCHANGE);
    }

    @Bean
    public DirectExchange readersExchange() {
        return new DirectExchange(ReaderEvents.EXCHANGE);
    }

    // a single queue for all the events, so that they are handled in the order in which they arrive
    @Bean
    public Queue lendingsQueue(final ReplicaIdentity replica) {
        final String name = LendingEvents.EXCHANGE + ".query." + replica.getId();
        return QueueBuilder.durable(name).deadLetterExchange("").deadLetterRoutingKey(name + ".dlq")
                .singleActiveConsumer().expires(UNUSED_QUEUE_EXPIRATION_MS).build();
    }

    @Bean
    public Queue lendingsDeadLetterQueue(final Queue lendingsQueue) {
        return QueueBuilder.durable(lendingsQueue.getName() + ".dlq").expires(UNUSED_QUEUE_EXPIRATION_MS).build();
    }

    @Bean
    public Declarables lendingBindings(final DirectExchange lendingsExchange, final DirectExchange booksExchange,
            final DirectExchange readersExchange, final Queue lendingsQueue) {
        return new Declarables(BindingBuilder.bind(lendingsQueue).to(lendingsExchange).with(LendingEvents.LENDING_CREATED),
                BindingBuilder.bind(lendingsQueue).to(lendingsExchange).with(LendingEvents.LENDING_RETURNED),
                BindingBuilder.bind(lendingsQueue).to(lendingsExchange).with(LendingEvents.LENDING_LOST),
                BindingBuilder.bind(lendingsQueue).to(booksExchange).with(BookEvents.BOOK_CREATED),
                BindingBuilder.bind(lendingsQueue).to(booksExchange).with(BookEvents.BOOK_UPDATED),
                BindingBuilder.bind(lendingsQueue).to(readersExchange).with(ReaderEvents.READER_CREATED),
                BindingBuilder.bind(lendingsQueue).to(readersExchange).with(ReaderEvents.READER_UPDATED));
    }
}
