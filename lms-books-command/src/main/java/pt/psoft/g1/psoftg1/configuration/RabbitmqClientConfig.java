package pt.psoft.g1.psoftg1.configuration;

import org.springframework.amqp.core.AmqpAdmin;
import org.springframework.amqp.core.Binding;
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
import pt.psoft.g1.psoftg1.bookmanagement.api.BookRabbitmqController;
import pt.psoft.g1.psoftg1.genremanagement.services.GenreMergeService;
import pt.psoft.g1.psoftg1.replication.CatalogReplicationService;
import pt.psoft.g1.psoftg1.replication.ReplicaIdentity;
import pt.psoft.g1.psoftg1.replication.seed.QueueBarrier;
import pt.psoft.g1.psoftg1.replication.seed.ReplicaStarter;
import pt.psoft.g1.psoftg1.replication.seed.SeedClient;
import pt.psoft.g1.psoftg1.replication.seed.SeedPageReader;
import pt.psoft.g1.psoftg1.replication.seed.SeedRequestListener;
import pt.psoft.g1.psoftg1.shared.model.AuthorEvents;
import pt.psoft.g1.psoftg1.shared.model.BookEvents;
import pt.psoft.g1.psoftg1.shared.model.GenreEvents;

import java.time.Duration;

@Profile("!test")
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
        final String name = BookEvents.EXCHANGE + ".replica." + replica.getId();
        return QueueBuilder.durable(name).deadLetterExchange("").deadLetterRoutingKey(DEAD_LETTER_QUEUE)
                .singleActiveConsumer().expires(UNUSED_QUEUE_EXPIRATION_MS).build();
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
                BindingBuilder.bind(replicaQueue).to(direct).with(BookEvents.BOOK_UPDATED),
                BindingBuilder.bind(replicaQueue).to(direct).with(GenreEvents.GENRE_MERGED));
    }

    // Read by lms-reader-command, but also declared here, so that no merge is lost if it has never started
    @Bean
    public Queue readersGenreMergesQueue() {
        return QueueBuilder.durable(GenreEvents.READERS_QUEUE).deadLetterExchange("")
                .deadLetterRoutingKey(GenreEvents.READERS_DEAD_LETTER_QUEUE).singleActiveConsumer().build();
    }

    @Bean
    public Binding readersGenreMergesBinding(DirectExchange direct, Queue readersGenreMergesQueue) {
        return BindingBuilder.bind(readersGenreMergesQueue).to(direct).with(GenreEvents.GENRE_MERGED);
    }

    @Bean
    public QueueBarrier queueBarrier(RabbitTemplate rabbitTemplate, Queue replicaQueue) {
        return new QueueBarrier(rabbitTemplate, replicaQueue);
    }

    @Bean
    public BookRabbitmqController bookRabbitmqController(CatalogReplicationService replicationService,
            GenreMergeService genreMergeService, QueueBarrier barrier) {
        return new BookRabbitmqController(replicationService, genreMergeService, barrier);
    }

    @Bean
    public SeedRequestListener seedRequestListener(SeedPageReader pageReader, QueueBarrier barrier) {
        return new SeedRequestListener(pageReader, barrier);
    }

    @Bean
    public SeedClient seedClient(RabbitTemplate rabbitTemplate, AmqpAdmin amqpAdmin, Queue seedQueue,
            ReplicaIdentity replica, CatalogReplicationService replicationService,
            GenreMergeService genreMergeService) {
        return new SeedClient(rabbitTemplate, amqpAdmin, seedQueue, replica, replicationService, genreMergeService);
    }

    @Bean
    public ReplicaStarter replicaStarter(SeedClient seedClient, ReplicaIdentity replica,
            RabbitListenerEndpointRegistry listeners) {
        return new ReplicaStarter(seedClient, replica, listeners);
    }
}
