package pt.psoft.g1.psoftg1.configuration;

import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import pt.psoft.g1.psoftg1.shared.model.MembershipEvents;
import pt.psoft.g1.psoftg1.shared.model.ReaderAccountEvents;
import pt.psoft.g1.psoftg1.shared.model.UserEvents;

/**
 * The queues of the requests are also declared by the services that read them, with the same arguments, so that no request
 * is lost if they have never started.
 */
@Configuration
public class MembershipClosureConfig {

    @Bean
    public Declarables membershipClosures(DirectExchange direct, Queue replicaQueue, Queue accountRequestsQueue) {
        final DirectExchange lendings = new DirectExchange(MembershipEvents.LENDINGS_EXCHANGE);
        final DirectExchange users = new DirectExchange(UserEvents.EXCHANGE);
        final Queue closures = QueueBuilder.durable(MembershipEvents.CLOSURES_QUEUE).deadLetterExchange("")
                .deadLetterRoutingKey(MembershipEvents.CLOSURES_DEAD_LETTER_QUEUE).singleActiveConsumer().build();
        return new Declarables(lendings, closures,
                QueueBuilder.durable(MembershipEvents.CLOSURES_DEAD_LETTER_QUEUE).build(),
                BindingBuilder.bind(closures).to(direct).with(MembershipEvents.CLOSURE_REQUESTED),
                BindingBuilder.bind(accountRequestsQueue).to(direct)
                        .with(ReaderAccountEvents.ACCOUNT_DISABLE_REQUESTED),
                BindingBuilder.bind(replicaQueue).to(lendings).with(MembershipEvents.CLOSURE_APPROVED),
                BindingBuilder.bind(replicaQueue).to(lendings).with(MembershipEvents.CLOSURE_REFUSED),
                BindingBuilder.bind(replicaQueue).to(users).with(ReaderAccountEvents.ACCOUNT_DISABLED));
    }
}
