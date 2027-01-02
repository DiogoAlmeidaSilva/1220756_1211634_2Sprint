package CDC.producer;

import au.com.dius.pact.provider.MessageAndMetadata;
import au.com.dius.pact.provider.PactVerifyProvider;
import au.com.dius.pact.provider.junit5.MessageTestTarget;
import au.com.dius.pact.provider.junit5.PactVerificationContext;
import au.com.dius.pact.provider.junit5.PactVerificationInvocationContextProvider;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.TestTemplate;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;
import org.springframework.test.util.ReflectionTestUtils;
import pt.psoft.g1.psoftg1.outbox.Outbox;
import pt.psoft.g1.psoftg1.outbox.OutboxEvent;
import pt.psoft.g1.psoftg1.outbox.OutboxRepository;
import pt.psoft.g1.psoftg1.replication.ChangeStamp;
import pt.psoft.g1.psoftg1.usermanagement.infrastructure.UserEventsPublisherImpl;
import pt.psoft.g1.psoftg1.usermanagement.model.Reader;
import pt.psoft.g1.psoftg1.usermanagement.model.User;
import pt.psoft.g1.psoftg1.usermanagement.publishers.UserEventsPublisher;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/**
 * Checks the user events and the answers to the request of an account, as they are stored in the
 * outbox, against the contracts of the services that receive them. The subclasses say where the contracts come from.
 */
public class UserProducerContract {
    private final OutboxRepository outbox = mock(OutboxRepository.class);
    private final UserEventsPublisher publisher = new UserEventsPublisherImpl(new Outbox(outbox, objectMapper()));

    @TestTemplate
    @ExtendWith(PactVerificationInvocationContextProvider.class)
    void testTemplate(PactVerificationContext context) {
        context.verifyInteraction();
    }

    @BeforeEach
    void before(PactVerificationContext context) {
        context.setTarget(new MessageTestTarget(List.of("CDC.producer")));
    }

    @PactVerifyProvider("a user created event")
    public MessageAndMetadata userCreated() {
        publisher.sendUserCreated(user(0L));
        return stored();
    }

    @PactVerifyProvider("a user updated event")
    public MessageAndMetadata userUpdated() {
        publisher.sendUserUpdated(user(1L));
        return stored();
    }

    @PactVerifyProvider("a user deleted event")
    public MessageAndMetadata userDeleted() {
        final User user = user(1L);
        user.setEnabled(false);
        publisher.sendUserDeleted(user);
        return stored();
    }

    @PactVerifyProvider("a reader account created answer")
    public MessageAndMetadata accountCreated() {
        publisher.sendReaderAccountCreated(7L);
        return stored();
    }

    @PactVerifyProvider("a reader account rejected answer")
    public MessageAndMetadata accountRejected() {
        publisher.sendReaderAccountRejected(8L, "Username already exists");
        return stored();
    }

    private static User user(long version) {
        final User user = Reader.newRegisteredReader(7L, "ana@mail.com", "hash", "Ana Silva",
                new ChangeStamp(1767000000000L, "replica"));
        // filled by the database in the real service
        ReflectionTestUtils.setField(user, "version", version);
        ReflectionTestUtils.setField(user, "createdAt", LocalDateTime.of(2026, 1, 1, 10, 0));
        return user;
    }

    /** With the date format that Spring Boot configures. */
    private static ObjectMapper objectMapper() {
        return Jackson2ObjectMapperBuilder.json().featuresToDisable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
                .build();
    }

    /** OutboxRelay sends the payload as it is and uses the type as routing key. */
    private MessageAndMetadata stored() {
        final ArgumentCaptor<OutboxEvent> event = ArgumentCaptor.forClass(OutboxEvent.class);
        verify(outbox).save(event.capture());
        return new MessageAndMetadata(event.getValue().getPayload().getBytes(StandardCharsets.UTF_8),
                Map.of("Content-Type", "application/json", "routingKey", event.getValue().getType()));
    }
}
