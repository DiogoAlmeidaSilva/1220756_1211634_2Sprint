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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import pt.psoft.g1.psoftg1.authormanagement.api.AuthorViewAMQP;
import pt.psoft.g1.psoftg1.bookmanagement.api.BookRabbitmqController;
import pt.psoft.g1.psoftg1.replication.CatalogReplicationService;
import pt.psoft.g1.psoftg1.shared.model.AuthorEvents;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

/**
 * What this service needs from the author events. The contract is only written to target/pacts if the
 * real listener can read the messages. When it changes, copy it to lms-books-command/src/test/resources/pacts,
 * where AuthorProducerCDCIT checks it.
 */
@PactConsumerTest
@ExtendWith(MockitoExtension.class)
class AuthorCDCDefinitionTest {
    private static final String PROVIDER = "author_event-producer";

    @Mock
    private CatalogReplicationService service;

    @InjectMocks
    private BookRabbitmqController listener;

    @Pact(provider = PROVIDER, consumer = "books_command_author-consumer")
    V4Pact authorEvents(MessagePactBuilder builder) {
        return builder.expectsToReceive("an author created event").withMetadata(metadata(AuthorEvents.AUTHOR_CREATED))
                .withContent(author())
                .expectsToReceive("an author updated event").withMetadata(metadata(AuthorEvents.AUTHOR_UPDATED))
                .withContent(author())
                .toPact();
    }

    @Test
    @PactTestFor(providerName = PROVIDER, pactMethod = "authorEvents", providerType = ProviderType.ASYNCH, pactVersion = PactSpecVersion.V4)
    void readsAuthorEvents(List<V4Interaction.AsynchronousMessage> messages) {
        messages.forEach(message -> listener.receive(received(message)));

        final ArgumentCaptor<AuthorViewAMQP> events = ArgumentCaptor.forClass(AuthorViewAMQP.class);
        verify(service, times(2)).apply(events.capture());
        events.getAllValues().forEach(event -> {
            assertEquals(1L, event.getAuthorNumber());
            assertEquals("José Saramago", event.getName());
            assertEquals("short bio", event.getBio());
            assertEquals("photo.png", event.getPhoto().getFileName());
            assertArrayEquals("foto".getBytes(StandardCharsets.UTF_8), event.getPhoto().getContent());
            assertEquals(0L, event.getPhotoStamp().getVersion());
            assertEquals(1L, event.contentStamp().getVersion());
            assertEquals(1767000000000L, event.getModifiedAt());
            assertEquals("replica", event.getModifiedBy());
        });
    }

    private static PactDslJsonBody author() {
        final PactDslJsonBody author = new PactDslJsonBody().integerType("authorNumber", 1L)
                .stringType("name", "José Saramago").stringType("bio", "short bio").integerType("version", 1L)
                .integerType("modifiedAt", 1767000000000L).stringType("modifiedBy", "replica");
        author.object("photo").stringType("fileName", "photo.png").stringType("content", "Zm90bw==").closeObject();
        author.object("photoStamp").integerType("version", 0L).closeObject();
        return author;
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
