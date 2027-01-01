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
import pt.psoft.g1.psoftg1.bookmanagement.api.BookRabbitmqController;
import pt.psoft.g1.psoftg1.replication.CatalogReplicationService;
import pt.psoft.g1.psoftg1.replication.ReplicaIdentity;
import pt.psoft.g1.psoftg1.replication.seed.ReplicaStarter;
import pt.psoft.g1.psoftg1.replication.seed.SeedClient;
import pt.psoft.g1.psoftg1.shared.model.AuthorEvents;
import pt.psoft.g1.psoftg1.shared.model.BookEvents;

import java.time.Duration;

@Configuration
public class RabbitmqClientConfig {
    private static final String DEAD_LETTER_QUEUE = BookEvents.EXCHANGE + ".dlq";
    private static final int UNUSED_QUEUE_EXPIRATION_MS = (int) Duration.ofDays(7).toMillis();
    private static final int SEED_REQUEST_TTL_MS = (int) Duration.ofSeconds(15).toMillis();

    @Bean
    public DirectExchange direct() {
        return new DirectExchange(BookEvents.EXCHANGE);
    }

    @Bean
    public Queue replicaQueue(ReplicaIdentity replica) {
        return QueueBuilder.durable(BookEvents.EXCHANGE + ".query." + replica.getId()).deadLetterExchange("")
                .deadLetterRoutingKey(DEAD_LETTER_QUEUE).singleActiveConsumer().expires(UNUSED_QUEUE_EXPIRATION_MS)
                .build();
    }

    @Bean
    public Queue deadLetterQueue() {
        return QueueBuilder.durable(DEAD_LETTER_QUEUE).build();
    }

    @Bean
    public Queue seedQueue() {
        return QueueBuilder.durable(BookEvents.EXCHANGE + ".seed").ttl(SEED_REQUEST_TTL_MS).build();
    }

    @Bean
    public Declarables replicaBindings(DirectExchange direct, Queue replicaQueue) {
        return new Declarables(BindingBuilder.bind(replicaQueue).to(direct).with(AuthorEvents.AUTHOR_CREATED),
                BindingBuilder.bind(replicaQueue).to(direct).with(AuthorEvents.AUTHOR_UPDATED),
                BindingBuilder.bind(replicaQueue).to(direct).with(BookEvents.BOOK_CREATED),
                BindingBuilder.bind(replicaQueue).to(direct).with(BookEvents.BOOK_UPDATED));
    }

    @Bean
    public BookRabbitmqController bookRabbitmqController(CatalogReplicationService replicationService) {
        return new BookRabbitmqController(replicationService);
    }

    @Bean
    public SeedClient seedClient(RabbitTemplate rabbitTemplate, AmqpAdmin amqpAdmin, Queue seedQueue,
            CatalogReplicationService replicationService) {
        return new SeedClient(rabbitTemplate, amqpAdmin, seedQueue, replicationService);
    }

    @Bean
    public ReplicaStarter replicaStarter(SeedClient seedClient, ReplicaIdentity replica,
            RabbitListenerEndpointRegistry listeners) {
        return new ReplicaStarter(seedClient, replica, listeners);
    }
}
