package pt.psoft.g1.psoftg1.usermanagement;

import org.springframework.amqp.core.Queue;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.amqp.rabbit.listener.SimpleMessageListenerContainer;
import org.springframework.amqp.rabbit.listener.adapter.MessageListenerAdapter;
import pt.psoft.g1.psoftg1.shared.model.UserEvents;

/**
 * Answers the seed requests as lms-authN+users-command, with two pages of one user
 */
final class FakeCommandSide {

    private FakeCommandSide() {
    }

    static SimpleMessageListenerContainer create(final ConnectionFactory connectionFactory, final String firstUser,
            final String secondUser) {
        new RabbitAdmin(connectionFactory).declareQueue(new Queue(UserEvents.SEED_QUEUE));
        final SimpleMessageListenerContainer container = new SimpleMessageListenerContainer(connectionFactory);
        container.setQueueNames(UserEvents.SEED_QUEUE);
        container.setMessageListener(new MessageListenerAdapter(new Object() {
            @SuppressWarnings("unused")
            public String handleMessage(final String request) {
                final boolean first = request.equals("{\"after\":0}");
                return String.format("{\"replicaId\":\"r\",\"users\":[%s],\"last\":%s}", first ? firstUser : secondUser,
                        !first);
            }
        }));
        return container;
    }
}
