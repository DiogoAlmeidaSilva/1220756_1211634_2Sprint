package pt.psoft.g1.psoftg1.replication;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pt.psoft.g1.psoftg1.authormanagement.api.AuthorViewAMQP;
import pt.psoft.g1.psoftg1.authormanagement.model.Author;
import pt.psoft.g1.psoftg1.authormanagement.repositories.AuthorRepository;
import pt.psoft.g1.psoftg1.bookmanagement.api.BookViewAMQP;
import pt.psoft.g1.psoftg1.bookmanagement.model.Book;
import pt.psoft.g1.psoftg1.bookmanagement.repositories.BookRepository;
import pt.psoft.g1.psoftg1.genremanagement.model.Genre;
import pt.psoft.g1.psoftg1.genremanagement.repositories.GenreRepository;
import pt.psoft.g1.psoftg1.shared.model.Photo;
import pt.psoft.g1.psoftg1.shared.repositories.PhotoRepository;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class CatalogReplicationService {
    private final BookRepository bookRepository;
    private final AuthorRepository authorRepository;
    private final GenreRepository genreRepository;
    private final PhotoRepository photoRepository;
    private final PhotoTransfer photoTransfer;

    @Transactional
    public boolean apply(BookViewAMQP event) {
        final Optional<Book> existing = bookRepository.findByIsbn(event.getIsbn());
        final ChangeStamp stamp = new ChangeStamp(event.getModifiedAt(), event.getModifiedBy());
        if (existing.isPresent() && !ChangeStamp.isNewer(event.getVersion(), stamp, existing.get().getVersion(),
                existing.get().getChangeStamp()))
            return false;

        final Genre genre = genreRepository.findByString(event.getGenre())
                .orElseGet(() -> genreRepository.save(new Genre(event.getGenre())));
        final List<Author> authors = findAuthors(event.getAuthorIds());
        final String photoFile = fileNameOf(event.getPhoto());
        final String oldPhotoFile = existing.map(book -> fileNameOf(book.getPhoto())).orElse(null);

        final Book book;
        if (existing.isPresent()) {
            book = existing.get();
            book.replaceContent(event.getTitle(), event.getDescription(), photoFile, genre, authors);
        } else {
            book = new Book(event.getIsbn(), event.getTitle(), event.getDescription(), genre, authors, photoFile);
        }
        book.setChangeStamp(stamp);
        bookRepository.save(book);
        bookRepository.overwriteVersion(event.getIsbn(), event.getVersion());
        replacePhotoFile(oldPhotoFile, event.getPhoto());
        return true;
    }

    @Transactional
    public boolean apply(AuthorViewAMQP event) {
        final Optional<Author> existing = authorRepository.findByAuthorNumber(event.getAuthorNumber());
        final ChangeStamp stamp = new ChangeStamp(event.getModifiedAt(), event.getModifiedBy());
        if (existing.isPresent() && !ChangeStamp.isNewer(event.getVersion(), stamp, existing.get().getVersion(),
                existing.get().getChangeStamp()))
            return false;

        final String photoFile = fileNameOf(event.getPhoto());
        final String oldPhotoFile = existing.map(author -> fileNameOf(author.getPhoto())).orElse(null);

        final Author author;
        if (existing.isPresent()) {
            author = existing.get();
            author.replaceContent(event.getName(), event.getBio(), photoFile);
        } else {
            author = Author.withNumber(event.getAuthorNumber(), event.getName(), event.getBio(), photoFile);
        }
        author.setChangeStamp(stamp);
        authorRepository.save(author);
        authorRepository.overwriteVersion(event.getAuthorNumber(), event.getVersion());
        replacePhotoFile(oldPhotoFile, event.getPhoto());
        return true;
    }

    private List<Author> findAuthors(List<Long> authorNumbers) {
        final List<Author> authors = new ArrayList<>();
        for (Long number : authorNumbers)
            authors.add(authorRepository.findByAuthorNumber(number)
                    .orElseThrow(() -> new IllegalArgumentException("Unknown author " + number)));
        return authors;
    }

    private void replacePhotoFile(String oldPhotoFile, PhotoAMQP newPhoto) {
        photoTransfer.store(newPhoto);
        if (oldPhotoFile != null && !Objects.equals(oldPhotoFile, fileNameOf(newPhoto))) {
            photoRepository.deleteByPhotoFile(oldPhotoFile);
            photoTransfer.delete(oldPhotoFile);
        }
    }

    private static String fileNameOf(PhotoAMQP photo) {
        return photo == null ? null : photo.getFileName();
    }

    private static String fileNameOf(Photo photo) {
        return photo == null ? null : photo.getPhotoFile();
    }
}
