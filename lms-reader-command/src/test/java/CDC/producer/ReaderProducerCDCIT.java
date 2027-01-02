package CDC.producer;

import au.com.dius.pact.provider.junitsupport.Provider;
import au.com.dius.pact.provider.junitsupport.loader.PactFolder;

/**
 * Uses copies of the contracts written by the *CDCDefinitionTest of the consumers, so it does not need a broker.
 */
@Provider("reader_details_event-producer")
@PactFolder("src/test/resources/pacts")
class ReaderProducerCDCIT extends ReaderProducerContract {
}
