package pt.psoft.g1.psoftg1.readermanagement.publishers;

import pt.psoft.g1.psoftg1.readermanagement.model.ReaderDetails;

public interface ReaderEventsPublisher {
    void sendAccountRequested(ReaderDetails reader, String passwordHash);

    void sendReaderCreated(ReaderDetails reader);

    void sendClosureRequested(ReaderDetails reader);

    void sendAccountDisableRequested(ReaderDetails reader);

    void sendReaderUpdated(ReaderDetails reader);
}
