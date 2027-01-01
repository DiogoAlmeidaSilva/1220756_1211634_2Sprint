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

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Writes the contracts to target/pacts. They are checked by LendingCDCConsumerIT and by the producers.
 */
@PactConsumerTest
class LendingCDCDefinitionTest {
    private static final String BOOKS = "book_event-producer";
    private static final String LENDINGS = "lending_event-producer";
    private static final UUID COPY = UUID.fromString("fdef7218-3f0a-4d3c-9b52-6a1f0c7f2e11");

    @Pact(provider = BOOKS, consumer = "lending_book_created-consumer")
    V4Pact bookCreated(MessagePactBuilder builder) {
        return pact(builder, "a book created event", book());
    }

    @Pact(provider = BOOKS, consumer = "lending_book_updated-consumer")
    V4Pact bookUpdated(MessagePactBuilder builder) {
        return pact(builder, "a book updated event", book());
    }

    @Pact(provider = LENDINGS, consumer = "lending_created-consumer")
    V4Pact lendingCreated(MessagePactBuilder builder) {
        return pact(builder, "a lending created event", lending());
    }

    @Pact(provider = LENDINGS, consumer = "lending_returned-consumer")
    V4Pact lendingReturned(MessagePactBuilder builder) {
        return pact(builder, "a lending returned event",
                lending().stringMatcher("returnedDate", "\\d{4}-\\d{2}-\\d{2}", "2026-01-20"));
    }

    @Pact(provider = LENDINGS, consumer = "lending_lost-consumer")
    V4Pact lendingLost(MessagePactBuilder builder) {
        return pact(builder, "a lending lost event", lending().stringValue("status", "LOST")
                .stringMatcher("lostDate", "\\d{4}-\\d{2}-\\d{2}", "2026-01-10"));
    }

    @Test
    @PactTestFor(providerName = BOOKS, pactMethod = "bookCreated", providerType = ProviderType.ASYNCH, pactVersion = PactSpecVersion.V4)
    void testBookCreated(List<V4Interaction.AsynchronousMessage> messages) {
    }

    @Test
    @PactTestFor(providerName = BOOKS, pactMethod = "bookUpdated", providerType = ProviderType.ASYNCH, pactVersion = PactSpecVersion.V4)
    void testBookUpdated(List<V4Interaction.AsynchronousMessage> messages) {
    }

    @Test
    @PactTestFor(providerName = LENDINGS, pactMethod = "lendingCreated", providerType = ProviderType.ASYNCH, pactVersion = PactSpecVersion.V4)
    void testLendingCreated(List<V4Interaction.AsynchronousMessage> messages) {
    }

    @Test
    @PactTestFor(providerName = LENDINGS, pactMethod = "lendingReturned", providerType = ProviderType.ASYNCH, pactVersion = PactSpecVersion.V4)
    void testLendingReturned(List<V4Interaction.AsynchronousMessage> messages) {
    }

    @Test
    @PactTestFor(providerName = LENDINGS, pactMethod = "lendingLost", providerType = ProviderType.ASYNCH, pactVersion = PactSpecVersion.V4)
    void testLendingLost(List<V4Interaction.AsynchronousMessage> messages) {
    }

    private static V4Pact pact(MessagePactBuilder builder, String description, PactDslJsonBody body) {
        return builder.expectsToReceive(description).withMetadata(Map.of("Content-Type", "application/json"))
                .withContent(body).toPact();
    }

    private static PactDslJsonBody book() {
        final PactDslJsonBody book = new PactDslJsonBody().stringType("isbn", "6475803429671").stringType("title", "title");
        book.minArrayLike("copies", 1).uuid("bookCopyId", COPY).stringMatcher("status", "IN_INVENTORY|LOST", "IN_INVENTORY")
                .closeObject().closeArray();
        return book;
    }

    private static PactDslJsonBody lending() {
        return new PactDslJsonBody().stringType("lendingNumber", "2026/1").stringType("isbn", "9789720706386")
                .stringType("bookTitle", "title").stringType("readerNumber", "2026/1")
                .stringType("readerUsername", "manuel@gmail.com")
                .stringMatcher("startDate", "\\d{4}-\\d{2}-\\d{2}", "2026-01-01")
                .stringMatcher("limitDate", "\\d{4}-\\d{2}-\\d{2}", "2026-01-16")
                .integerType("fineValuePerDayInCents", 200).integerType("version", 1)
                .uuid("bookCopyId", COPY);
    }
}
