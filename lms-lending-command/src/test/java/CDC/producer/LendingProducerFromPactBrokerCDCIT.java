package CDC.producer;

import au.com.dius.pact.provider.junitsupport.Provider;
import au.com.dius.pact.provider.junitsupport.loader.PactBroker;
import au.com.dius.pact.provider.junitsupport.loader.PactBrokerAuth;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

/**
 * Needs the Pact Broker of lms-books/PactDockerCompose.yml. Run with -Dpact.broker=true.
 */
@EnabledIfSystemProperty(named = "pact.broker", matches = "true")
@Provider("lending_event-producer")
@PactBroker(url = "http://localhost:9292", authentication = @PactBrokerAuth(username = "admin", password = "admin"))
class LendingProducerFromPactBrokerCDCIT extends LendingProducerContract {
}
