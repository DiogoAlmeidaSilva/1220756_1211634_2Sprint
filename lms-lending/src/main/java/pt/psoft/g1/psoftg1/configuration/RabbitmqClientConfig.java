package pt.psoft.g1.psoftg1.configuration;

import org.springframework.amqp.core.DirectExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

@Profile("!test")
@Configuration
public class RabbitmqClientConfig {

    // Exchange where this service publishes its own events
    @Bean
    public DirectExchange direct() {
        return new DirectExchange("LMS.lendings");
    }

    // TODO: queues/bindings to consume events from other services (e.g. LMS.books)
}
