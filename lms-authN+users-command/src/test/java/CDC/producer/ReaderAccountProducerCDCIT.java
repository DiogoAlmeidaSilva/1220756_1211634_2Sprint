package CDC.producer;

import au.com.dius.pact.provider.junitsupport.Provider;
import au.com.dius.pact.provider.junitsupport.loader.PactFolder;

/**
 * Uses a copy of the contracts written by MembershipCDCDefinitionTest of lms-reader-command, so it does not need a broker.
 */
@Provider("reader_account_event-producer")
@PactFolder("src/test/resources/pacts")
class ReaderAccountProducerCDCIT extends ReaderAccountProducerContract {
}
