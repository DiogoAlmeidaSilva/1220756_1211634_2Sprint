package CDC.producer;

import au.com.dius.pact.provider.MessageAndMetadata;
import au.com.dius.pact.provider.PactVerifyProvider;
import au.com.dius.pact.provider.junit5.MessageTestTarget;
import au.com.dius.pact.provider.junit5.PactVerificationContext;
import au.com.dius.pact.provider.junit5.PactVerificationInvocationContextProvider;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.TestTemplate;
import org.junit.jupiter.api.extension.ExtendWith;
import pt.psoft.g1.psoftg1.bookmanagement.model.Book;
import pt.psoft.g1.psoftg1.lendingmanagement.api.LendingViewAMQP;
import pt.psoft.g1.psoftg1.lendingmanagement.api.LendingViewAMQPMapperImpl;
import pt.psoft.g1.psoftg1.lendingmanagement.infrastructure.LendingEventsOutboxPublisherImpl;
import pt.psoft.g1.psoftg1.lendingmanagement.model.Lending;
import pt.psoft.g1.psoftg1.lendingmanagement.publishers.LendingEventsPublisher;
import pt.psoft.g1.psoftg1.outbox.Outbox;
import pt.psoft.g1.psoftg1.readermanagement.model.ReaderDetails;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.mockito.Mockito.mock;

/**
 * The messages checked against the contracts. The subclasses say where the contracts come from.
 */
public class LendingProducerContract {
    private final LendingEventsPublisher publisher = new LendingEventsOutboxPublisherImpl(
            new LendingViewAMQPMapperImpl(), mock(Outbox.class));

    @TestTemplate
    @ExtendWith(PactVerificationInvocationContextProvider.class)
    void testTemplate(PactVerificationContext context) {
        context.verifyInteraction();
    }

    @BeforeEach
    void before(PactVerificationContext context) {
        context.setTarget(new MessageTestTarget(List.of("CDC.producer")));
    }

    @PactVerifyProvider("a lending created event")
    public MessageAndMetadata lendingCreated() throws JsonProcessingException {
        return message(publisher.sendLendingCreated(lending()));
    }

    @PactVerifyProvider("a lending returned event")
    public MessageAndMetadata lendingReturned() throws JsonProcessingException {
        final Lending lending = lending();
        lending.setReturned(0, "good book");
        return message(publisher.sendLendingReturned(lending));
    }

    @PactVerifyProvider("a lending lost event")
    public MessageAndMetadata lendingLost() throws JsonProcessingException {
        final Lending lending = lending();
        lending.markAsLost();
        return message(publisher.sendLendingLost(lending));
    }

    private static Lending lending() {
        return new Lending(new Book("9789720706386", "title"), new ReaderDetails("2026/1", "manuel@gmail.com"), UUID.randomUUID(), 15, 200);
    }

    private static MessageAndMetadata message(LendingViewAMQP event) throws JsonProcessingException {
        return new MessageAndMetadata(new ObjectMapper().writeValueAsBytes(event),
                Map.of("Content-Type", "application/json"));
    }
}
