package pt.psoft.g1.psoftg1.configuration;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import pt.psoft.g1.psoftg1.shared.model.UserEvents;

/**
 * Each instance has its own database and its own queue. The queue is durable, so that the events sent while the instance
 * is down are handled when it is back.
 */
@Configuration
public class RabbitmqClientConfig {

    @Bean
    public DirectExchange direct() {
        return new DirectExchange(UserEvents.EXCHANGE);
    }

    @Bean
    public Queue usersQueue(@Value("${users.query.queue}") final String name) {
        return new Queue(name);
    }

    @Bean
    public Declarables userBindings(final DirectExchange direct, final Queue usersQueue) {
        return new Declarables(bind(usersQueue, direct, UserEvents.USER_CREATED),
                bind(usersQueue, direct, UserEvents.USER_UPDATED), bind(usersQueue, direct, UserEvents.USER_DELETED));
    }

    private static Binding bind(final Queue queue, final DirectExchange exchange, final String event) {
        return BindingBuilder.bind(queue).to(exchange).with(event);
    }
}
