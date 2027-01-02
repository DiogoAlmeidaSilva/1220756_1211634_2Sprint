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
import pt.psoft.g1.psoftg1.genremanagement.api.GenreMergeListener;
import pt.psoft.g1.psoftg1.genremanagement.services.GenreMergeService;
import pt.psoft.g1.psoftg1.readermanagement.api.ReaderEventsListener;
import pt.psoft.g1.psoftg1.readermanagement.services.MembershipService;
import pt.psoft.g1.psoftg1.readermanagement.services.ReaderAccountService;
import pt.psoft.g1.psoftg1.replication.ReaderReplicationService;
import pt.psoft.g1.psoftg1.replication.ReplicaIdentity;
import pt.psoft.g1.psoftg1.replication.seed.QueueBarrier;
import pt.psoft.g1.psoftg1.replication.seed.ReplicaStarter;
import pt.psoft.g1.psoftg1.replication.seed.SeedClient;
import pt.psoft.g1.psoftg1.replication.seed.SeedPageReader;
import pt.psoft.g1.psoftg1.replication.seed.SeedRequestListener;
import pt.psoft.g1.psoftg1.shared.model.GenreEvents;
import pt.psoft.g1.psoftg1.shared.model.ReaderAccountEvents;
import pt.psoft.g1.psoftg1.shared.model.ReaderEvents;
import pt.psoft.g1.psoftg1.shared.model.UserEvents;

import java.time.Duration;

@Profile("!test")
@Configuration
public class RabbitmqClientConfig {
    private static final String DEAD_LETTER_QUEUE = ReaderEvents.EXCHANGE + ".dlq";
    private static final int UNUSED_QUEUE_EXPIRATION_MS = (int) Duration.ofDays(7).toMillis();
    private static final int SEED_REQUEST_TTL_MS = (int) Duration.ofSeconds(15).toMillis();

    @Bean
    public DirectExchange direct() {
        return new DirectExchange(ReaderEvents.EXCHANGE);
    }

    @Bean
    public DirectExchange usersExchange() {
        return new DirectExchange(UserEvents.EXCHANGE);
    }

    @Bean
    public Queue replicaQueue(ReplicaIdentity replica) {
        final String name = ReaderEvents.EXCHANGE + ".replica." + replica.getId();
        return QueueBuilder.durable(name).deadLetterExchange("").deadLetterRoutingKey(DEAD_LETTER_QUEUE)
                .singleActiveConsumer().expires(UNUSED_QUEUE_EXPIRATION_MS).build();
    }

    @Bean
    public Queue deadLetterQueue() {
        return QueueBuilder.durable(DEAD_LETTER_QUEUE).build();
    }

    @Bean
    public Queue seedQueue() {
        return QueueBuilder.durable(ReaderEvents.EXCHANGE + ".seed").ttl(SEED_REQUEST_TTL_MS).build();
    }

    @Bean
    public Declarables replicaBindings(DirectExchange direct, DirectExchange usersExchange, Queue replicaQueue) {
        return new Declarables(
                BindingBuilder.bind(replicaQueue).to(direct).with(ReaderEvents.READER_CREATED),
                BindingBuilder.bind(replicaQueue).to(direct).with(ReaderEvents.READER_UPDATED),
                BindingBuilder.bind(replicaQueue).to(direct).with(GenreEvents.GENRE_MERGED),
                BindingBuilder.bind(replicaQueue).to(usersExchange).with(ReaderAccountEvents.ACCOUNT_CREATED),
                BindingBuilder.bind(replicaQueue).to(usersExchange).with(ReaderAccountEvents.ACCOUNT_REJECTED));
    }

    // Also declared by lms-books-command, with the same arguments, which binds it to its exchange
    @Bean
    public Queue genreMergesQueue() {
        return QueueBuilder.durable(GenreEvents.READERS_QUEUE).deadLetterExchange("")
                .deadLetterRoutingKey(GenreEvents.READERS_DEAD_LETTER_QUEUE).singleActiveConsumer().build();
    }

    @Bean
    public GenreMergeListener genreMergeListener(GenreMergeService genreMergeService) {
        return new GenreMergeListener(genreMergeService);
    }

    // Read by lms-authN+users-command, but also declared here, so that no request is lost if it has never started
    @Bean
    public Queue accountRequestsQueue() {
        return QueueBuilder.durable(ReaderAccountEvents.REQUESTS_QUEUE).deadLetterExchange("")
                .deadLetterRoutingKey(ReaderAccountEvents.REQUESTS_DEAD_LETTER_QUEUE).singleActiveConsumer().build();
    }

    @Bean
    public Queue accountRequestsDeadLetterQueue() {
        return QueueBuilder.durable(ReaderAccountEvents.REQUESTS_DEAD_LETTER_QUEUE).build();
    }

    @Bean
    public Binding accountRequestsBinding(DirectExchange direct, Queue accountRequestsQueue) {
        return BindingBuilder.bind(accountRequestsQueue).to(direct).with(ReaderAccountEvents.ACCOUNT_REQUESTED);
    }

    @Bean
    public QueueBarrier queueBarrier(RabbitTemplate rabbitTemplate, Queue replicaQueue) {
        return new QueueBarrier(rabbitTemplate, replicaQueue);
    }

    @Bean
    public ReaderEventsListener readerEventsListener(ReaderReplicationService replicationService,
            GenreMergeService genreMergeService, ReaderAccountService accountService,
            MembershipService membershipService, QueueBarrier barrier) {
        return new ReaderEventsListener(replicationService, genreMergeService, accountService, membershipService,
                barrier);
    }

    @Bean
    public SeedRequestListener seedRequestListener(SeedPageReader pageReader, QueueBarrier barrier) {
        return new SeedRequestListener(pageReader, barrier);
    }

    @Bean
    public SeedClient seedClient(RabbitTemplate rabbitTemplate, AmqpAdmin amqpAdmin, Queue seedQueue,
            ReplicaIdentity replica, ReaderReplicationService replicationService,
            GenreMergeService genreMergeService) {
        return new SeedClient(rabbitTemplate, amqpAdmin, seedQueue, replica, replicationService, genreMergeService);
    }

    @Bean
    public ReplicaStarter replicaStarter(SeedClient seedClient, ReplicaIdentity replica,
            RabbitListenerEndpointRegistry listeners) {
        return new ReplicaStarter(seedClient, replica, listeners);
    }
}
