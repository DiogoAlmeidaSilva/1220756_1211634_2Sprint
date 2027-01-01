package pt.psoft.g1.psoftg1.configuration;

import org.springframework.amqp.core.AmqpAdmin;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.rabbit.listener.RabbitListenerEndpointRegistry;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import pt.psoft.g1.psoftg1.replication.LendingReplicationService;
import pt.psoft.g1.psoftg1.replication.ReplicaEventsListener;
import pt.psoft.g1.psoftg1.replication.ReplicaIdentity;
import pt.psoft.g1.psoftg1.replication.seed.BookCatalogSeeder;
import pt.psoft.g1.psoftg1.replication.seed.QueueBarrier;
import pt.psoft.g1.psoftg1.replication.seed.ReaderCatalogSeeder;
import pt.psoft.g1.psoftg1.replication.seed.ReplicaStarter;
import pt.psoft.g1.psoftg1.replication.seed.SeedClient;
import pt.psoft.g1.psoftg1.replication.seed.SeedPageReader;
import pt.psoft.g1.psoftg1.replication.seed.SeedRequestListener;
import pt.psoft.g1.psoftg1.shared.model.BookEvents;
import pt.psoft.g1.psoftg1.shared.model.LendingEvents;
import pt.psoft.g1.psoftg1.shared.model.ReaderEvents;

import java.time.Duration;

@Profile("!test")
@Configuration
public class RabbitmqClientConfig {
    private static final int UNUSED_QUEUE_EXPIRATION_MS = (int) Duration.ofDays(7).toMillis();
    private static final int SEED_REQUEST_TTL_MS = (int) Duration.ofSeconds(15).toMillis();

    // Exchange where this service publishes its own events
    @Bean
    public DirectExchange direct() {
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

    @Bean
    public Queue replicaQueue(ReplicaIdentity replica) {
        final String name = LendingEvents.EXCHANGE + ".replica." + replica.getId();
        return QueueBuilder.durable(name).deadLetterExchange("").deadLetterRoutingKey(name + ".dlq")
                .singleActiveConsumer().expires(UNUSED_QUEUE_EXPIRATION_MS).build();
    }

    @Bean
    public Queue replicaDeadLetterQueue(Queue replicaQueue) {
        return QueueBuilder.durable(replicaQueue.getName() + ".dlq").expires(UNUSED_QUEUE_EXPIRATION_MS).build();
    }

    @Bean
    public Queue seedQueue() {
        return QueueBuilder.durable(LendingEvents.EXCHANGE + ".seed").ttl(SEED_REQUEST_TTL_MS).build();
    }

    @Bean
    public Declarables replicaBindings(DirectExchange direct, DirectExchange booksExchange,
            DirectExchange readersExchange, Queue replicaQueue) {
        return new Declarables(BindingBuilder.bind(replicaQueue).to(direct).with(LendingEvents.LENDING_CREATED),
                BindingBuilder.bind(replicaQueue).to(direct).with(LendingEvents.LENDING_RETURNED),
                BindingBuilder.bind(replicaQueue).to(direct).with(LendingEvents.LENDING_LOST),
                BindingBuilder.bind(replicaQueue).to(booksExchange).with(BookEvents.BOOK_CREATED),
                BindingBuilder.bind(replicaQueue).to(booksExchange).with(BookEvents.BOOK_UPDATED),
                BindingBuilder.bind(replicaQueue).to(readersExchange).with(ReaderEvents.READER_CREATED),
                BindingBuilder.bind(replicaQueue).to(readersExchange).with(ReaderEvents.READER_UPDATED));
    }

    @Bean
    public QueueBarrier queueBarrier(RabbitTemplate rabbitTemplate, Queue replicaQueue) {
        return new QueueBarrier(rabbitTemplate, replicaQueue);
    }

    @Bean
    public ReplicaEventsListener replicaEventsListener(LendingReplicationService replicationService,
            QueueBarrier barrier) {
        return new ReplicaEventsListener(replicationService, barrier);
    }

    @Bean
    public SeedRequestListener seedRequestListener(SeedPageReader pageReader, QueueBarrier barrier) {
        return new SeedRequestListener(pageReader, barrier);
    }

    @Bean
    public SeedClient seedClient(RabbitTemplate rabbitTemplate, AmqpAdmin amqpAdmin, Queue seedQueue,
            ReplicaIdentity replica, LendingReplicationService replicationService) {
        return new SeedClient(rabbitTemplate, amqpAdmin, seedQueue, replica, replicationService);
    }

    @Bean
    public ReplicaStarter replicaStarter(SeedClient seedClient, ReplicaIdentity replica,
            RabbitListenerEndpointRegistry listeners) {
        return new ReplicaStarter(seedClient, replica, listeners);
    }

    @Bean
    public BookCatalogSeeder bookCatalogSeeder(RabbitTemplate rabbitTemplate, AmqpAdmin amqpAdmin,
            LendingReplicationService replicationService) {
        return new BookCatalogSeeder(rabbitTemplate, amqpAdmin, replicationService);
    }

    @Bean
    public ReaderCatalogSeeder readerCatalogSeeder(RabbitTemplate rabbitTemplate, AmqpAdmin amqpAdmin,
            LendingReplicationService replicationService) {
        return new ReaderCatalogSeeder(rabbitTemplate, amqpAdmin, replicationService);
    }
}
