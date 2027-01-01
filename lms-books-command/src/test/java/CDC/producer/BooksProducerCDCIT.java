package CDC.producer;

import au.com.dius.pact.provider.MessageAndMetadata;
import au.com.dius.pact.provider.PactVerifyProvider;
import au.com.dius.pact.provider.junitsupport.Provider;
import au.com.dius.pact.provider.junitsupport.loader.PactFolder;
import com.fasterxml.jackson.core.JsonProcessingException;

@Provider("book_event-producer")
@PactFolder("target/pacts")
public class BooksProducerCDCIT extends BooksProducerCDCBase {
    @PactVerifyProvider("a book created event")
    public MessageAndMetadata bookCreated() throws JsonProcessingException {
        return createdEvent();
    }

    @PactVerifyProvider("a book updated event")
    public MessageAndMetadata bookUpdated() throws JsonProcessingException {
        return updatedEvent();
    }
}
