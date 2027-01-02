package CDC.consumer;

import au.com.dius.pact.consumer.MessagePactBuilder;
import au.com.dius.pact.consumer.dsl.PactDslJsonBody;
import au.com.dius.pact.consumer.junit5.PactConsumerTest;
import au.com.dius.pact.consumer.junit5.PactTestFor;
import au.com.dius.pact.consumer.junit5.ProviderType;
import au.com.dius.pact.core.model.PactSpecVersion;
import au.com.dius.pact.core.model.V4Interaction;
import au.com.dius.pact.core.model.V4Pact;
import au.com.dius.pact.core.model.annotations.Pact;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;
import pt.psoft.g1.psoftg1.shared.model.UserEvents;
import pt.psoft.g1.psoftg1.usermanagement.api.UserRabbitmqController;
import pt.psoft.g1.psoftg1.usermanagement.api.UserViewAMQP;
import pt.psoft.g1.psoftg1.usermanagement.services.UserProjection;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

/**
 * What this service needs from the user events. The contract is only written to target/pacts if the
 * real listener can read the messages. When it changes, copy it to lms-authN+users-command/src/test/resources/pacts,
 * where UserProducerCDCIT checks it.
 */
@PactConsumerTest
class UserCDCDefinitionTest {
    private static final String USERS = "user_event-producer";

    @Pact(provider = USERS, consumer = "user_query_user-consumer")
    V4Pact userEvents(MessagePactBuilder builder) {
        return builder.expectsToReceive("a user created event").withMetadata(metadata(UserEvents.USER_CREATED))
                .withContent(user())
                .expectsToReceive("a user updated event").withMetadata(metadata(UserEvents.USER_UPDATED))
                .withContent(user())
                .expectsToReceive("a user deleted event").withMetadata(metadata(UserEvents.USER_DELETED))
                .withContent(user())
                .toPact();
    }

    @Test
    @PactTestFor(providerName = USERS, pactMethod = "userEvents", providerType = ProviderType.ASYNCH, pactVersion = PactSpecVersion.V4)
    void readsUserEvents(List<V4Interaction.AsynchronousMessage> messages) {
        final UserProjection service = mock(UserProjection.class);
        final UserRabbitmqController listener = new UserRabbitmqController(service, objectMapper());

        messages.forEach(message -> listener.receiveUserEvent(received(message)));

        final ArgumentCaptor<UserViewAMQP> events = ArgumentCaptor.forClass(UserViewAMQP.class);
        verify(service, times(3)).apply(events.capture());
        final UserViewAMQP expected = new UserViewAMQP(7L, "ana@mail.com", "Ana Silva",
                LocalDateTime.of(2026, 1, 1, 10, 0), true, 1L, 1767000000000L, "replica");
        assertEquals(List.of(expected, expected, expected), events.getAllValues());
    }

    private static PactDslJsonBody user() {
        return new PactDslJsonBody().integerType("id", 7L).stringType("username", "ana@mail.com")
                .stringType("name", "Ana Silva").booleanType("enabled", true)
                .stringMatcher("createdAt", "\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}.*", "2026-01-01T10:00:00")
                .integerType("version", 1L).integerType("changedAt", 1767000000000L)
                .stringType("changedBy", "replica");
    }

    /** Reads dates, as the one of Spring Boot. */
    private static ObjectMapper objectMapper() {
        return Jackson2ObjectMapperBuilder.json().build();
    }

    private static Map<String, Object> metadata(String routingKey) {
        return Map.of("Content-Type", "application/json", "routingKey", routingKey);
    }

    /** The routing key comes from the contract, as the producer has to use the one that the listener expects. */
    private static Message received(V4Interaction.AsynchronousMessage message) {
        final MessageProperties properties = new MessageProperties();
        properties.setReceivedRoutingKey((String) message.getContents().getMetadata().get("routingKey"));
        return new Message(message.getContents().getContents().valueAsString().getBytes(StandardCharsets.UTF_8),
                properties);
    }
}
