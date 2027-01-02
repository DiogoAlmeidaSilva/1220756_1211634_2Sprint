package CDC.producerbroker;

import CDC.producer.MembershipProducerContract;
import au.com.dius.pact.provider.junitsupport.Provider;
import au.com.dius.pact.provider.junitsupport.loader.PactBroker;
import au.com.dius.pact.provider.junitsupport.loader.PactBrokerAuth;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

/**
 * Needs the Pact Broker of lms-books-command/PactDockerCompose.yml, with the contracts of
 * lms-lending-command and lms-authN+users-command. Run with -Dpact.broker=true.
 */
@EnabledIfSystemProperty(named = "pact.broker", matches = "true")
@Provider("reader_event-producer")
@PactBroker(url = "http://localhost:9292", authentication = @PactBrokerAuth(username = "admin", password = "admin"))
class MembershipProducerFromPactBrokerCDCIT extends MembershipProducerContract {
}
