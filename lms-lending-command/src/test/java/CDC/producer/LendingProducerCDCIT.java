package CDC.producer;

import au.com.dius.pact.provider.junitsupport.Provider;
import au.com.dius.pact.provider.junitsupport.loader.PactFolder;

@Provider("lending_event-producer")
@PactFolder("target/pacts")
class LendingProducerCDCIT extends LendingProducerContract {
}
