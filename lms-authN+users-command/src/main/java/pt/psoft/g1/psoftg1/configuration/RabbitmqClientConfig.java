package pt.psoft.g1.psoftg1.configuration;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.core.AmqpAdmin;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.rabbit.listener.RabbitListenerEndpointRegistry;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import pt.psoft.g1.psoftg1.replication.ReplicaIdentity;
import pt.psoft.g1.psoftg1.replication.seed.QueueBarrier;
import pt.psoft.g1.psoftg1.replication.seed.ReplicaStarter;
import pt.psoft.g1.psoftg1.replication.seed.SeedClient;
import pt.psoft.g1.psoftg1.replication.seed.SeedPageReader;
import pt.psoft.g1.psoftg1.replication.seed.SeedRequestListener;
import pt.psoft.g1.psoftg1.shared.model.ReaderAccountEvents;
import pt.psoft.g1.psoftg1.shared.model.ReaderEvents;
import pt.psoft.g1.psoftg1.shared.model.UserEvents;
import pt.psoft.g1.psoftg1.usermanagement.services.UserReplicationService;

import java.time.Duration;

@Configuration
public class RabbitmqClientConfig {
    private static final int UNUSED_QUEUE_EXPIRATION_MS = (int) Duration.ofDays(7).toMillis();
    private static final int SEED_REQUEST_TTL_MS = (int) Duration.ofSeconds(15).toMillis();

    @Bean
    public DirectExchange direct() {
        return new DirectExchange(UserEvents.EXCHANGE);
    }

    // a single queue for all the events, so that they are handled in the order in which they were sent.
    // it is durable, so that the events sent while this replica is stopped are not lost
    @Bean
    public Queue replicaQueue(final ReplicaIdentity replica) {
        final String name = UserEvents.EXCHANGE + ".replica." + replica.getId();
        return QueueBuilder.durable(name).deadLetterExchange("").deadLetterRoutingKey(name + ".dlq")
                .singleActiveConsumer().expires(UNUSED_QUEUE_EXPIRATION_MS).build();
    }

    @Bean
    public Queue replicaDeadLetterQueue(final Queue replicaQueue) {
        return QueueBuilder.durable(replicaQueue.getName() + ".dlq").expires(UNUSED_QUEUE_EXPIRATION_MS).build();
    }

    // shared by all the replicas and also used by lms-authN+users-query
    @Bean
    public Queue seedQueue() {
        return QueueBuilder.durable(UserEvents.SEED_QUEUE).ttl(SEED_REQUEST_TTL_MS).build();
    }

    @Bean
    public Declarables replicaBindings(final DirectExchange direct, final Queue replicaQueue) {
        return new Declarables(bind(replicaQueue, direct, UserEvents.USER_CREATED),
                bind(replicaQueue, direct, UserEvents.USER_UPDATED),
                bind(replicaQueue, direct, UserEvents.USER_DELETED));
    }

    @Bean
    public DirectExchange readersExchange() {
        return new DirectExchange(ReaderEvents.EXCHANGE);
    }

    // shared by all the replicas and also declared by lms-reader-command, with the same arguments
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
    public Binding accountRequestsBinding(final DirectExchange readersExchange, final Queue accountRequestsQueue) {
        return bind(accountRequestsQueue, readersExchange, ReaderAccountEvents.ACCOUNT_REQUESTED);
    }

    // the same queue, so that an account is never disabled before it is created
    @Bean
    public Binding accountDisableRequestsBinding(final DirectExchange readersExchange,
            final Queue accountRequestsQueue) {
        return bind(accountRequestsQueue, readersExchange, ReaderAccountEvents.ACCOUNT_DISABLE_REQUESTED);
    }

    private static Binding bind(final Queue queue, final DirectExchange exchange, final String event) {
        return BindingBuilder.bind(queue).to(exchange).with(event);
    }

    @Bean
    public QueueBarrier queueBarrier(final RabbitTemplate rabbitTemplate, final Queue replicaQueue) {
        return new QueueBarrier(rabbitTemplate, replicaQueue);
    }

    @Bean
    public SeedRequestListener seedRequestListener(final SeedPageReader pageReader, final QueueBarrier barrier,
            final ObjectMapper objectMapper) {
        return new SeedRequestListener(pageReader, barrier, objectMapper);
    }

    @Bean
    public SeedClient seedClient(final RabbitTemplate rabbitTemplate, final AmqpAdmin amqpAdmin, final Queue seedQueue,
            final ReplicaIdentity replica, final UserReplicationService replicationService,
            final ObjectMapper objectMapper) {
        return new SeedClient(rabbitTemplate, amqpAdmin, seedQueue, replica, replicationService, objectMapper);
    }

    @Bean
    @ConditionalOnProperty(name = "lms.replication.enabled", matchIfMissing = true)
    public ReplicaStarter replicaStarter(final SeedClient seedClient, final ReplicaIdentity replica,
            final RabbitListenerEndpointRegistry listeners) {
        return new ReplicaStarter(seedClient, replica, listeners);
    }
}
