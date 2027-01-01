package CDC.producer;

import au.com.dius.pact.provider.junitsupport.Provider;
import au.com.dius.pact.provider.junitsupport.loader.PactFolder;

/**
 * Uses a copy of the contract written by ReadersCDCDefinitionTest of lms-reader-command, so it does not need a broker.
 */
@Provider("genre_event-producer")
@PactFolder("src/test/resources/pacts")
class GenreMergeProducerCDCIT extends GenreMergeProducerContract {
}
