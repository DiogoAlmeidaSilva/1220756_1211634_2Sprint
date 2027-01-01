package pt.psoft.g1.psoftg1.replication;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pt.psoft.g1.psoftg1.authormanagement.api.AuthorViewAMQP;
import pt.psoft.g1.psoftg1.authormanagement.model.Author;
import pt.psoft.g1.psoftg1.authormanagement.repositories.AuthorRepository;
import pt.psoft.g1.psoftg1.bookmanagement.api.BookCopyAMQP;
import pt.psoft.g1.psoftg1.bookmanagement.api.BookViewAMQP;
import pt.psoft.g1.psoftg1.bookmanagement.api.LendingLostAMQP;
import pt.psoft.g1.psoftg1.bookmanagement.model.Book;
import pt.psoft.g1.psoftg1.bookmanagement.model.BookCopy;
import pt.psoft.g1.psoftg1.bookmanagement.model.BookCopyStatus;
import pt.psoft.g1.psoftg1.bookmanagement.repositories.BookCopyRepository;
import pt.psoft.g1.psoftg1.bookmanagement.repositories.BookRepository;
import pt.psoft.g1.psoftg1.genremanagement.model.Genre;
import pt.psoft.g1.psoftg1.genremanagement.repositories.GenreRepository;
import pt.psoft.g1.psoftg1.outbox.Outbox;
import pt.psoft.g1.psoftg1.shared.model.AuthorEvents;
import pt.psoft.g1.psoftg1.shared.model.BookEvents;
import pt.psoft.g1.psoftg1.shared.model.EntityWithPhoto;
import pt.psoft.g1.psoftg1.shared.model.Photo;
import pt.psoft.g1.psoftg1.shared.repositories.PhotoRepository;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class CatalogReplicationService {
    private final BookRepository bookRepository;
    private final BookCopyRepository bookCopyRepository;
    private final AuthorRepository authorRepository;
    private final GenreRepository genreRepository;
    private final PhotoRepository photoRepository;
    private final PhotoTransfer photoTransfer;
    private final Outbox outbox;

    @Transactional
    public boolean apply(BookViewAMQP event) {
        final boolean newCopies = applyCopies(event);
        final Optional<Book> existing = bookRepository.findByIsbn(event.getIsbn());
        if (existing.isEmpty()) {
            final Book book = new Book(event.getIsbn(), event.getTitle(), event.getDescription(),
                    findGenre(event.getGenre()), findAuthors(event.getAuthorIds()), fileNameOf(event.getPhoto()));
            book.markCreated(event.contentStamp(), event.getPhotoStamp());
            bookRepository.save(book);
            photoTransfer.store(event.getPhoto());
            return true;
        }

        final Book book = existing.get();
        final boolean newContent = event.contentStamp().isNewerThan(book.getContentStamp());
        final boolean newPhoto = event.getPhotoStamp().isNewerThan(book.getPhotoStamp());
        if (newContent)
            book.replaceContent(event.getTitle(), event.getDescription(), findGenre(event.getGenre()),
                    findAuthors(event.getAuthorIds()), event.contentStamp());
        if (newPhoto)
            replacePhoto(book, event.getPhoto(), event.getPhotoStamp());
        return newContent || newPhoto || newCopies;
    }

    @Transactional
    public boolean apply(AuthorViewAMQP event) {
        final Optional<Author> existing = authorRepository.findByAuthorNumber(event.getAuthorNumber());
        if (existing.isEmpty()) {
            final Author author = Author.withNumber(event.getAuthorNumber(), event.getName(), event.getBio(),
                    fileNameOf(event.getPhoto()));
            author.markCreated(event.contentStamp(), event.getPhotoStamp());
            authorRepository.save(author);
            photoTransfer.store(event.getPhoto());
            return true;
        }

        final Author author = existing.get();
        final boolean newContent = event.contentStamp().isNewerThan(author.getContentStamp());
        final boolean newPhoto = event.getPhotoStamp().isNewerThan(author.getPhotoStamp());
        if (newContent)
            author.replaceContent(event.getName(), event.getBio(), event.contentStamp());
        if (newPhoto)
            replacePhoto(author, event.getPhoto(), event.getPhotoStamp());
        return newContent || newPhoto;
    }

    // the copy may not exist yet, if the loss arrives before the book
    @Transactional
    public void apply(LendingLostAMQP event) {
        if (event.bookCopyId() == null || event.isbn() == null)
            throw new IllegalArgumentException("Missing bookCopyId or isbn");

        final BookCopy copy = bookCopyRepository.findById(event.bookCopyId())
                .orElseGet(() -> new BookCopy(event.bookCopyId(), event.isbn()));
        copy.markAsLost();
        bookCopyRepository.save(copy);
    }

    @Transactional
    public void applyAndPublish(BookViewAMQP event) {
        if (apply(event))
            outbox.add(BookEvents.BOOK_UPDATED, event);
    }

    @Transactional
    public void applyAndPublish(AuthorViewAMQP event) {
        if (apply(event))
            outbox.add(AuthorEvents.AUTHOR_UPDATED, event);
    }

    private boolean applyCopies(BookViewAMQP event) {
        boolean changed = false;
        for (BookCopyAMQP received : event.getCopies()) {
            final Optional<BookCopy> existing = bookCopyRepository.findById(received.bookCopyId());
            final BookCopy copy = existing.orElseGet(() -> new BookCopy(received.bookCopyId(), event.getIsbn()));
            final boolean newLoss = received.status() == BookCopyStatus.LOST && copy.getStatus() != BookCopyStatus.LOST;
            if (newLoss)
                copy.markAsLost();
            if (existing.isEmpty() || newLoss) {
                bookCopyRepository.save(copy);
                changed = true;
            }
        }
        return changed;
    }

    private List<Author> findAuthors(List<Long> authorNumbers) {
        final List<Author> authors = new ArrayList<>();
        for (Long number : authorNumbers)
            authors.add(authorRepository.findByAuthorNumber(number)
                    .orElseThrow(() -> new IllegalArgumentException("Unknown author " + number)));
        return authors;
    }

    private Genre findGenre(String genre) {
        return genreRepository.findByString(genre).orElseGet(() -> genreRepository.save(new Genre(genre)));
    }

    private void replacePhoto(EntityWithPhoto entity, PhotoAMQP newPhoto, ChangeStamp stamp) {
        final String oldFile = fileNameOf(entity.getPhoto());
        final String newFile = fileNameOf(newPhoto);
        entity.replacePhoto(newFile, stamp);
        photoTransfer.store(newPhoto);
        if (oldFile != null && !oldFile.equals(newFile)) {
            photoRepository.deleteByPhotoFile(oldFile);
            photoTransfer.delete(oldFile);
        }
    }

    private static String fileNameOf(PhotoAMQP photo) {
        return photo == null ? null : photo.getFileName();
    }

    private static String fileNameOf(Photo photo) {
        return photo == null ? null : photo.getPhotoFile();
    }
}
