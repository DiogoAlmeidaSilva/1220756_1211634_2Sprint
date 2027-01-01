package CDC.consumer;


import au.com.dius.pact.core.model.*;

import au.com.dius.pact.core.model.messaging.Message;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;

import pt.psoft.g1.psoftg1.bookmanagement.api.BookRabbitmqController;
import pt.psoft.g1.psoftg1.bookmanagement.api.BookViewAMQP;
import pt.psoft.g1.psoftg1.genremanagement.services.GenreMergeService;
import pt.psoft.g1.psoftg1.replication.CatalogReplicationService;
import pt.psoft.g1.psoftg1.replication.seed.QueueBarrier;
import pt.psoft.g1.psoftg1.shared.model.BookEvents;

import java.io.File;
import java.nio.charset.StandardCharsets;

import java.util.List;


import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.NONE
        ,classes = {BookRabbitmqController.class, CatalogReplicationService.class}
)
public class BooksCDCConsumerIT {

  @MockBean
  CatalogReplicationService replicationService;

  @MockBean
  GenreMergeService genreMergeService;

  @MockBean
  QueueBarrier barrier;

  @Autowired
  BookRabbitmqController listener;

  @Test
  void testMessageProcessing() throws Exception {

    // Use PactReader to load the Pact file
    File pactFile = new File("target/pacts/book_created-consumer-book_event-producer.json");
    PactReader pactReader = DefaultPactReader.INSTANCE;

    Pact pact = pactReader.loadPact(pactFile);

    List<Message> messagesGeneratedByPact = pact.asMessagePact().get().getMessages();
    for (Message messageGeneratedByPact : messagesGeneratedByPact) {
      // Convert the Pact message to a String (JSON payload)
      String jsonReceived = messageGeneratedByPact.contentsAsString();

      // prepare message properties
      MessageProperties messageProperties = new MessageProperties();
      messageProperties.setContentType("application/json");
      messageProperties.setReceivedRoutingKey(BookEvents.BOOK_CREATED);

      // Create a Spring AMQP Message with the JSON payload and optional headers
      org.springframework.amqp.core.Message messageToBeSentByRabbit = new org.springframework.amqp.core.Message(jsonReceived.getBytes(StandardCharsets.UTF_8), messageProperties);

      // Simulate receiving the message in the RabbitMQ listener
      assertDoesNotThrow(() -> {
        listener.receive(messageToBeSentByRabbit);
      });

      // somehow optional: verify interactions with the mocked service
      verify(replicationService, times(1)).apply(any(BookViewAMQP.class));
    }
  }
}