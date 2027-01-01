package pt.psoft.g1.psoftg1.replication;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import pt.psoft.g1.psoftg1.authormanagement.api.AuthorViewAMQP;
import pt.psoft.g1.psoftg1.authormanagement.model.Author;
import pt.psoft.g1.psoftg1.authormanagement.repositories.AuthorRepository;
import pt.psoft.g1.psoftg1.bookmanagement.api.BookViewAMQP;
import pt.psoft.g1.psoftg1.bookmanagement.model.Book;
import pt.psoft.g1.psoftg1.bookmanagement.model.BookAuthor;
import pt.psoft.g1.psoftg1.bookmanagement.repositories.BookRepository;
import pt.psoft.g1.psoftg1.shared.model.Photo;

import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class CatalogReplicationService {
    private final BookRepository bookRepository;
    private final AuthorRepository authorRepository;

    public synchronized boolean apply(BookViewAMQP event) {
        final Optional<Book> existing = bookRepository.findByIsbn(event.getIsbn());
        final boolean newContent = existing.map(book -> event.contentStamp().isNewerThan(book.getContentStamp()))
                .orElse(true);
        final boolean newPhoto = existing.map(book -> event.getPhotoStamp().isNewerThan(book.getPhotoStamp()))
                .orElse(true);
        if (!newContent && !newPhoto)
            return false;

        final Book received = new Book(event.getIsbn(), event.getTitle(), event.getDescription(), event.getGenre(),
                newContent ? event.getAuthorIds().stream().map(this::findAuthor).toList() : List.of(),
                Photo.from(event.getPhoto()), event.contentStamp(), event.getPhotoStamp());
        final Book content = newContent ? received : existing.get();
        final Book photo = newPhoto ? received : existing.get();
        bookRepository.save(new Book(event.getIsbn(), content.getTitle(), content.getDescription(),
                content.getGenre(), content.getAuthors(), photo.getPhoto(), content.getContentStamp(),
                photo.getPhotoStamp()));
        return true;
    }

    public synchronized boolean apply(AuthorViewAMQP event) {
        final Optional<Author> existing = authorRepository.findByAuthorNumber(event.getAuthorNumber());
        final boolean newContent = existing.map(author -> event.contentStamp().isNewerThan(author.getContentStamp()))
                .orElse(true);
        final boolean newPhoto = existing.map(author -> event.getPhotoStamp().isNewerThan(author.getPhotoStamp()))
                .orElse(true);
        if (!newContent && !newPhoto)
            return false;

        final Author received = new Author(event.getAuthorNumber(), event.getName(), event.getBio(),
                Photo.from(event.getPhoto()), event.contentStamp(), event.getPhotoStamp());
        final Author content = newContent ? received : existing.get();
        final Author photo = newPhoto ? received : existing.get();
        if (existing.isPresent() && newContent)
            bookRepository.renameAuthor(event.getAuthorNumber(), event.getName());
        authorRepository.save(new Author(event.getAuthorNumber(), content.getName(), content.getBio(),
                photo.getPhoto(), content.getContentStamp(), photo.getPhotoStamp()));
        return true;
    }

    private BookAuthor findAuthor(Long authorNumber) {
        return authorRepository.findByAuthorNumber(authorNumber)
                .map(author -> new BookAuthor(authorNumber, author.getName()))
                .orElseThrow(() -> new IllegalArgumentException("Unknown author " + authorNumber));
    }
}
