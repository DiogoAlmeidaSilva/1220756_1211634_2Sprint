package CDC.consumer;

import au.com.dius.pact.consumer.MessagePactBuilder;
import au.com.dius.pact.consumer.dsl.PactDslJsonBody;
import au.com.dius.pact.consumer.dsl.PactDslJsonRootValue;
import au.com.dius.pact.consumer.junit5.PactConsumerTest;
import au.com.dius.pact.consumer.junit5.PactTestFor;
import au.com.dius.pact.consumer.junit5.ProviderType;
import au.com.dius.pact.core.model.PactSpecVersion;
import au.com.dius.pact.core.model.V4Interaction;
import au.com.dius.pact.core.model.V4Pact;
import au.com.dius.pact.core.model.annotations.Pact;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import pt.psoft.g1.psoftg1.readermanagement.api.ReaderEventsListener;
import pt.psoft.g1.psoftg1.readermanagement.api.ReaderViewAMQP;
import pt.psoft.g1.psoftg1.readermanagement.services.ReaderAccountService;
import pt.psoft.g1.psoftg1.replication.ReaderReplicationService;
import pt.psoft.g1.psoftg1.shared.model.ReaderAccountEvents;
import pt.psoft.g1.psoftg1.shared.model.ReaderEvents;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

/**
 * What this service needs from the events of the other replicas and from the answers of lms-authN+users-command to the
 * request of an account. The contracts are only written to target/pacts if the real listener can read the messages.
 * When they change, copy them to src/test/resources/pacts of the service that sends the messages, where
 * ReaderProducerCDCIT and UserProducerCDCIT check them.
 */
@PactConsumerTest
@ExtendWith(MockitoExtension.class)
class ReaderCDCDefinitionTest {
    private static final String READERS = "reader_details_event-producer";
    private static final String USERS = "user_event-producer";

    @Mock
    private ReaderReplicationService service;

    @Mock
    private ReaderAccountService accountService;

    @InjectMocks
    private ReaderEventsListener listener;

    @Pact(provider = READERS, consumer = "reader_command_reader-consumer")
    V4Pact readerEvents(MessagePactBuilder builder) {
        return builder.expectsToReceive("a reader created event").withMetadata(metadata(ReaderEvents.READER_CREATED))
                .withContent(reader())
                .expectsToReceive("a reader updated event").withMetadata(metadata(ReaderEvents.READER_UPDATED))
                .withContent(reader())
                .toPact();
    }

    @Pact(provider = USERS, consumer = "reader_command_account-consumer")
    V4Pact accountAnswers(MessagePactBuilder builder) {
        return builder.expectsToReceive("a reader account created answer").withMetadata(metadata(ReaderAccountEvents.ACCOUNT_CREATED))
                .withContent(new PactDslJsonBody().integerType("userId", 7L))
                .expectsToReceive("a reader account rejected answer").withMetadata(metadata(ReaderAccountEvents.ACCOUNT_REJECTED))
                .withContent(new PactDslJsonBody().integerType("userId", 8L).stringType("reason", "Username already exists"))
                .toPact();
    }

    @Test
    @PactTestFor(providerName = READERS, pactMethod = "readerEvents", providerType = ProviderType.ASYNCH, pactVersion = PactSpecVersion.V4)
    void readsReaderEvents(List<V4Interaction.AsynchronousMessage> messages) {
        messages.forEach(message -> listener.receive(received(message)));

        final ArgumentCaptor<ReaderViewAMQP> events = ArgumentCaptor.forClass(ReaderViewAMQP.class);
        verify(service, times(2)).apply(events.capture());
        events.getAllValues().forEach(event -> {
            assertEquals("2026/1", event.getReaderNumber());
            assertEquals("ana@mail.com", event.getUsername());
            assertEquals("Ana Silva", event.getFullName());
            assertEquals("2000-01-01", event.getBirthDate());
            assertEquals("919191919", event.getPhoneNumber());
            assertTrue(event.isGdprConsent());
            assertTrue(event.isMarketingConsent());
            assertTrue(event.isThirdPartySharingConsent());
            assertEquals(List.of("Fantasia"), event.getInterestList());
            assertEquals("photo.png", event.getPhoto().getFileName());
            assertArrayEquals("foto".getBytes(StandardCharsets.UTF_8), event.getPhoto().getContent());
            assertEquals(0L, event.getPhotoStamp().getVersion());
            assertEquals(1L, event.contentStamp().getVersion());
            assertEquals(1767000000000L, event.getModifiedAt());
            assertEquals("replica", event.getModifiedBy());
        });
    }

    @Test
    @PactTestFor(providerName = USERS, pactMethod = "accountAnswers", providerType = ProviderType.ASYNCH, pactVersion = PactSpecVersion.V4)
    void readsAccountAnswers(List<V4Interaction.AsynchronousMessage> messages) {
        messages.forEach(message -> listener.receive(received(message)));

        verify(accountService).confirm(7L);
        verify(accountService).reject(8L, "Username already exists");
    }

    private static PactDslJsonBody reader() {
        final PactDslJsonBody reader = new PactDslJsonBody().stringType("readerNumber", "2026/1")
                .stringType("username", "ana@mail.com").stringType("fullName", "Ana Silva")
                .stringMatcher("birthDate", "\\d{4}-\\d{2}-\\d{2}", "2000-01-01")
                .stringType("phoneNumber", "919191919").booleanType("gdprConsent", true)
                .booleanType("marketingConsent", true).booleanType("thirdPartySharingConsent", true)
                .minArrayLike("interestList", 1, PactDslJsonRootValue.stringType("Fantasia"), 1).integerType("version", 1L)
                .integerType("modifiedAt", 1767000000000L).stringType("modifiedBy", "replica");
        reader.object("photo").stringType("fileName", "photo.png").stringType("content", "Zm90bw==").closeObject();
        reader.object("photoStamp").integerType("version", 0L).closeObject();
        return reader;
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
