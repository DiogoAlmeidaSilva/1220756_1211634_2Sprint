package pt.psoft.g1.psoftg1.replication;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import pt.psoft.g1.psoftg1.authormanagement.api.AuthorViewAMQP;
import pt.psoft.g1.psoftg1.authormanagement.api.AuthorViewAMQPMapper;
import pt.psoft.g1.psoftg1.authormanagement.model.Author;
import pt.psoft.g1.psoftg1.bookmanagement.api.BookCopyAMQP;
import pt.psoft.g1.psoftg1.bookmanagement.api.BookViewAMQP;
import pt.psoft.g1.psoftg1.bookmanagement.api.BookViewAMQPMapper;
import pt.psoft.g1.psoftg1.bookmanagement.model.Book;
import pt.psoft.g1.psoftg1.bookmanagement.repositories.BookCopyRepository;

@Component
@RequiredArgsConstructor
public class CatalogEventFactory {
    private final BookViewAMQPMapper bookMapper;
    private final AuthorViewAMQPMapper authorMapper;
    private final PhotoTransfer photoTransfer;
    private final BookCopyRepository bookCopyRepository;

    public BookViewAMQP toEvent(Book book) {
        final BookViewAMQP event = bookMapper.toBookViewAMQP(book);
        event.setPhoto(photoTransfer.toEvent(book.getPhoto()));
        event.setCopies(bookCopyRepository.findByIsbn(book.getIsbn()).stream()
                .map(copy -> new BookCopyAMQP(copy.getBookCopyId(), copy.getStatus())).toList());
        return event;
    }

    public AuthorViewAMQP toEvent(Author author) {
        final AuthorViewAMQP event = authorMapper.toAuthorViewAMQP(author);
        event.setPhoto(photoTransfer.toEvent(author.getPhoto()));
        return event;
    }
}
