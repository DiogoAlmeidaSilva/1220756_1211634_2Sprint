package pt.psoft.g1.psoftg1.authormanagement.infrastructure.publishers.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import pt.psoft.g1.psoftg1.authormanagement.api.AuthorViewAMQP;
import pt.psoft.g1.psoftg1.authormanagement.model.Author;
import pt.psoft.g1.psoftg1.authormanagement.publishers.AuthorEventsPublisher;
import pt.psoft.g1.psoftg1.outbox.Outbox;
import pt.psoft.g1.psoftg1.replication.CatalogEventFactory;
import pt.psoft.g1.psoftg1.shared.model.AuthorEvents;

@Service
@RequiredArgsConstructor
public class AuthorEventsOutboxPublisherImpl implements AuthorEventsPublisher {
    private final CatalogEventFactory eventFactory;
    private final Outbox outbox;

    @Override
    public AuthorViewAMQP sendAuthorCreated(Author author) {
        return send(author, AuthorEvents.AUTHOR_CREATED);
    }

    @Override
    public AuthorViewAMQP sendAuthorUpdated(Author author) {
        return send(author, AuthorEvents.AUTHOR_UPDATED);
    }

    private AuthorViewAMQP send(Author author, String type) {
        final AuthorViewAMQP event = eventFactory.toEvent(author);
        outbox.add(type, event);
        return event;
    }
}
