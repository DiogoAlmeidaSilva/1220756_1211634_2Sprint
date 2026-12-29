package pt.psoft.g1.psoftg1.bookmanagement.infrastructure.publishers.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import pt.psoft.g1.psoftg1.bookmanagement.api.BookViewAMQP;
import pt.psoft.g1.psoftg1.bookmanagement.model.Book;
import pt.psoft.g1.psoftg1.bookmanagement.publishers.BookEventsPublisher;
import pt.psoft.g1.psoftg1.outbox.Outbox;
import pt.psoft.g1.psoftg1.replication.CatalogEventFactory;
import pt.psoft.g1.psoftg1.shared.model.BookEvents;

@Service
@RequiredArgsConstructor
public class BookEventsOutboxPublisherImpl implements BookEventsPublisher {
    private final CatalogEventFactory eventFactory;
    private final Outbox outbox;

    @Override
    public BookViewAMQP sendBookCreated(Book book) {
        return send(book, BookEvents.BOOK_CREATED);
    }

    @Override
    public BookViewAMQP sendBookUpdated(Book book) {
        return send(book, BookEvents.BOOK_UPDATED);
    }

    private BookViewAMQP send(Book book, String type) {
        final BookViewAMQP event = eventFactory.toEvent(book);
        outbox.add(type, event);
        return event;
    }
}
