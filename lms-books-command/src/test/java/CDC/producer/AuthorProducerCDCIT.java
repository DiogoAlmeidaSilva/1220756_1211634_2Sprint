package CDC.producer;

import au.com.dius.pact.provider.junitsupport.Provider;
import au.com.dius.pact.provider.junitsupport.loader.PactFolder;

/**
 * Uses copies of the contracts written by the *CDCDefinitionTest of the consumers, so it does not need a broker.
 */
@Provider("author_event-producer")
@PactFolder("src/test/resources/pacts")
class AuthorProducerCDCIT extends AuthorProducerContract {
}
