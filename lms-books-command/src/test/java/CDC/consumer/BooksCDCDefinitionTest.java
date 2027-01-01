package CDC.consumer;

import au.com.dius.pact.consumer.MessagePactBuilder;
import au.com.dius.pact.consumer.dsl.PactDslJsonBody;
import au.com.dius.pact.consumer.junit5.PactConsumerTest;
import au.com.dius.pact.consumer.junit5.PactConsumerTestExt;
import au.com.dius.pact.consumer.junit5.PactTestFor;
import au.com.dius.pact.consumer.junit5.ProviderType;
import au.com.dius.pact.core.model.PactSpecVersion;
import au.com.dius.pact.core.model.V4Interaction;
import au.com.dius.pact.core.model.V4Pact;
import au.com.dius.pact.core.model.annotations.Pact;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import pt.psoft.g1.psoftg1.bookmanagement.api.BookRabbitmqController;
import pt.psoft.g1.psoftg1.genremanagement.services.GenreMergeService;
import pt.psoft.g1.psoftg1.replication.CatalogReplicationService;
import pt.psoft.g1.psoftg1.replication.seed.QueueBarrier;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@ExtendWith(PactConsumerTestExt.class)
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.NONE
        ,classes = {BookRabbitmqController.class, CatalogReplicationService.class}
)
@PactConsumerTest
@PactTestFor(providerName = "book_event-producer", providerType = ProviderType.ASYNCH, pactVersion = PactSpecVersion.V4)
public class BooksCDCDefinitionTest {

  @MockBean
  CatalogReplicationService replicationService;

  @MockBean
  GenreMergeService genreMergeService;

  @MockBean
  QueueBarrier barrier;

  @Autowired
  BookRabbitmqController listener;

  @Pact(consumer = "book_created-consumer")
  V4Pact createBookCreatedPact(MessagePactBuilder builder) {
    PactDslJsonBody body = new PactDslJsonBody();
    body.stringType("isbn", "6475803429671");
    body.stringType("title", "title");
    body.stringType("description", "description");
    body.stringType("genre", "Infantil");
    body.array("authorIds")
            .integerType(1)
            .closeArray();
    body.integerType("version", 0);
    body.integerType("modifiedAt", 1767000000000L);
    body.stringType("modifiedBy", "replica");

    Map<String, Object> metadata = new HashMap<>();
    metadata.put("Content-Type", "application/json");

    return builder.expectsToReceive("a book created event").withMetadata(metadata).withContent(body).toPact();
  }

  @Pact(consumer = "book_updated-consumer")
  V4Pact createBookUpdatedPact(MessagePactBuilder builder) {
    PactDslJsonBody body = new PactDslJsonBody()
            .stringType("isbn", "6475803429671")
            .stringType("title", "updated title")
            .stringType("description", "description")
            .stringType("genre", "Infantil");
        body.array("authorIds")
            .integerType(1)
            .closeArray();

    body.integerType("version", 1);
    body.integerType("modifiedAt", 1767000000000L);
    body.stringType("modifiedBy", "replica");

    Map<String, Object> metadata = new HashMap<>();
    metadata.put("Content-Type", "application/json");

    return builder.expectsToReceive("a book updated event")
            .withMetadata(metadata)
            .withContent(body)
            .toPact();
  }
//
// The following tests are now defined as IT tests, so that the definition of contract and the tests are decoupled.
// Yet, while the body of the tests can be elsewhere, the method signature must be defined here so the contract is generated.
//
  @Test
  @PactTestFor(pactMethod = "createBookCreatedPact")
  void testBookCreated(List<V4Interaction.AsynchronousMessage> messages) {
  }

  @Test
  @PactTestFor(pactMethod = "createBookUpdatedPact")
  void testBookUpdated(List<V4Interaction.AsynchronousMessage> messages) {
  }
}
