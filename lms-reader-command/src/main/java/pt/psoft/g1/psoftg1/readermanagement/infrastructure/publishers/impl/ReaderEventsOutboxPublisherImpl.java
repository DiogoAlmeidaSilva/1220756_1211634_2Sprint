package pt.psoft.g1.psoftg1.readermanagement.infrastructure.publishers.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import pt.psoft.g1.psoftg1.outbox.Outbox;
import pt.psoft.g1.psoftg1.readermanagement.api.ReaderAccountRequestAMQP;
import pt.psoft.g1.psoftg1.readermanagement.model.ReaderDetails;
import pt.psoft.g1.psoftg1.readermanagement.publishers.ReaderEventsPublisher;
import pt.psoft.g1.psoftg1.replication.ReaderEventFactory;
import pt.psoft.g1.psoftg1.shared.model.ReaderAccountEvents;
import pt.psoft.g1.psoftg1.shared.model.ReaderEvents;

@Service
@RequiredArgsConstructor
public class ReaderEventsOutboxPublisherImpl implements ReaderEventsPublisher {
    private final ReaderEventFactory eventFactory;
    private final Outbox outbox;

    @Override
    public void sendAccountRequested(ReaderDetails reader, String passwordHash) {
        outbox.add(ReaderAccountEvents.ACCOUNT_REQUESTED, new ReaderAccountRequestAMQP(reader.getPendingAccountId(),
                reader.getUsername(), passwordHash, reader.getName()));
    }

    @Override
    public void sendReaderCreated(ReaderDetails reader) {
        outbox.add(ReaderEvents.READER_CREATED, eventFactory.toEvent(reader));
    }

    @Override
    public void sendReaderUpdated(ReaderDetails reader) {
        outbox.add(ReaderEvents.READER_UPDATED, eventFactory.toEvent(reader));
    }
}
