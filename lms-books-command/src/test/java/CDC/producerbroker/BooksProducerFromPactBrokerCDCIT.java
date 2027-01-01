package CDC.producerbroker;

import CDC.producer.BooksProducerCDCBase;
import au.com.dius.pact.provider.MessageAndMetadata;
import au.com.dius.pact.provider.PactVerifyProvider;
import au.com.dius.pact.provider.junitsupport.Provider;
import au.com.dius.pact.provider.junitsupport.loader.PactBroker;
import au.com.dius.pact.provider.junitsupport.loader.PactBrokerAuth;
import com.fasterxml.jackson.core.JsonProcessingException;

@Provider("book_event-producer")
@PactBroker(url = "http://localhost:9292", authentication = @PactBrokerAuth(username = "admin", password = "admin"))
public class BooksProducerFromPactBrokerCDCIT extends BooksProducerCDCBase {
    @PactVerifyProvider("a book created event")
    public MessageAndMetadata bookCreated() throws JsonProcessingException {
        return createdEvent();
    }

    @PactVerifyProvider("a book updated event")
    public MessageAndMetadata bookUpdated() throws JsonProcessingException {
        return updatedEvent();
    }
}
