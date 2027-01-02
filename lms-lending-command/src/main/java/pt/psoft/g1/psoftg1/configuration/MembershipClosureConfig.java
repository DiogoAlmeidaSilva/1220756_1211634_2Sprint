package pt.psoft.g1.psoftg1.configuration;

import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import pt.psoft.g1.psoftg1.readermanagement.api.MembershipClosureListener;
import pt.psoft.g1.psoftg1.readermanagement.services.MembershipClosureService;
import pt.psoft.g1.psoftg1.shared.model.MembershipEvents;

@Profile("!test")
@Configuration
public class MembershipClosureConfig {

    // the queue is also declared by lms-reader-command, with the same arguments
    @Bean
    public Declarables membershipClosures(DirectExchange readersExchange) {
        final Queue closures = QueueBuilder.durable(MembershipEvents.CLOSURES_QUEUE).deadLetterExchange("")
                .deadLetterRoutingKey(MembershipEvents.CLOSURES_DEAD_LETTER_QUEUE).singleActiveConsumer().build();
        return new Declarables(closures, QueueBuilder.durable(MembershipEvents.CLOSURES_DEAD_LETTER_QUEUE).build(),
                BindingBuilder.bind(closures).to(readersExchange).with(MembershipEvents.CLOSURE_REQUESTED));
    }

    @Bean
    public MembershipClosureListener membershipClosureListener(MembershipClosureService closureService) {
        return new MembershipClosureListener(closureService);
    }
}
