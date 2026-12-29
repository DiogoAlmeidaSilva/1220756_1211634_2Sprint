package pt.psoft.g1.psoftg1.replication;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import pt.psoft.g1.psoftg1.authormanagement.api.AuthorViewAMQP;
import pt.psoft.g1.psoftg1.authormanagement.api.AuthorViewAMQPMapper;
import pt.psoft.g1.psoftg1.authormanagement.model.Author;
import pt.psoft.g1.psoftg1.bookmanagement.api.BookViewAMQP;
import pt.psoft.g1.psoftg1.bookmanagement.api.BookViewAMQPMapper;
import pt.psoft.g1.psoftg1.bookmanagement.model.Book;

@Component
@RequiredArgsConstructor
public class CatalogEventFactory {
    private final BookViewAMQPMapper bookMapper;
    private final AuthorViewAMQPMapper authorMapper;
    private final PhotoTransfer photoTransfer;

    public BookViewAMQP toEvent(Book book) {
        final BookViewAMQP event = bookMapper.toBookViewAMQP(book);
        event.setPhoto(photoTransfer.toEvent(book.getPhoto()));
        return event;
    }

    public AuthorViewAMQP toEvent(Author author) {
        final AuthorViewAMQP event = authorMapper.toAuthorViewAMQP(author);
        event.setPhoto(photoTransfer.toEvent(author.getPhoto()));
        return event;
    }
}
