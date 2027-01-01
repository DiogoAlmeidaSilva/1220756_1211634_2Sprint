package pt.psoft.g1.psoftg1.readermanagement.publishers;

import pt.psoft.g1.psoftg1.readermanagement.model.ReaderDetails;

public interface ReaderEventsPublisher {
    void sendReaderCreated(ReaderDetails reader);

    void sendReaderUpdated(ReaderDetails reader);
}
