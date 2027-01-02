package CDC.producer;

import au.com.dius.pact.provider.junitsupport.Provider;
import au.com.dius.pact.provider.junitsupport.loader.PactFolder;

/**
 * Uses a copy of the contracts written by lms-lending-command and lms-authN+users-command, so it does not need a broker.
 */
@Provider("reader_event-producer")
@PactFolder("src/test/resources/pacts")
class MembershipProducerCDCIT extends MembershipProducerContract {
}
