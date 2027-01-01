package pt.psoft.g1.psoftg1.bookmanagement.services;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.PropertySource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.springframework.web.multipart.MultipartFile;
import pt.psoft.g1.psoftg1.authormanagement.model.Author;
import pt.psoft.g1.psoftg1.bookmanagement.model.*;
import pt.psoft.g1.psoftg1.bookmanagement.publishers.BookEventsPublisher;
import pt.psoft.g1.psoftg1.bookmanagement.repositories.BookCopyRepository;
import pt.psoft.g1.psoftg1.bookmanagement.repositories.BookRepository;
import lombok.RequiredArgsConstructor;
import pt.psoft.g1.psoftg1.genremanagement.repositories.GenreRepository;
import pt.psoft.g1.psoftg1.authormanagement.repositories.AuthorRepository;
import pt.psoft.g1.psoftg1.exceptions.ConflictException;
import pt.psoft.g1.psoftg1.exceptions.NotFoundException;
import pt.psoft.g1.psoftg1.replication.ChangeStamp;
import pt.psoft.g1.psoftg1.replication.ReplicaIdentity;
import pt.psoft.g1.psoftg1.genremanagement.model.Genre;
import pt.psoft.g1.psoftg1.shared.repositories.PhotoRepository;

import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
@PropertySource({ "classpath:config/library.properties" })
public class BookServiceImpl implements BookService {

    private final BookRepository bookRepository;
    private final BookCopyRepository bookCopyRepository;
    private final GenreRepository genreRepository;
    private final AuthorRepository authorRepository;
    private final PhotoRepository photoRepository;

    private final BookEventsPublisher bookEventsPublisher;
    private final ReplicaIdentity replica;

    @Value("${suggestionsLimitPerGenre}")
    private long suggestionsLimitPerGenre;

    @Override
    @Transactional
    public Book create(CreateBookRequest request, String isbn) {

        if (bookRepository.findByIsbn(isbn).isPresent()) {
            throw new ConflictException("Book with ISBN " + isbn + " already exists");
        }

        final List<Author> authors = getAuthors(request.getAuthors());

        final Genre genre = genreRepository.findByString(String.valueOf(request.getGenre()))
                .orElseThrow(() -> new NotFoundException("Genre not found"));

        final Book newBook = new Book(isbn, request.getTitle(), request.getDescription(), genre, authors,
                request.getPhotoURI());
        final ChangeStamp stamp = ChangeStamp.createdBy(replica.getId());
        newBook.markCreated(stamp, stamp);

        final Book savedBook = bookRepository.save(newBook);
        for (int i = 0; i < request.getCopies(); i++)
            bookCopyRepository.save(new BookCopy(isbn));
        bookEventsPublisher.sendBookCreated(savedBook);

        return savedBook;
    }

    @Override
    @Transactional
    public Book update(UpdateBookRequest request, Long currentVersion) {

        final Book book = findByIsbn(request.getIsbn());

        final MultipartFile photo = request.getPhoto();
        String photoURI = request.getPhotoURI();
        if (photo == null && photoURI != null || photo != null && photoURI == null) {
            photoURI = null;
        }

        Genre genre = null;
        if (request.getGenre() != null) {
            genre = genreRepository.findByString(request.getGenre())
                    .orElseThrow(() -> new NotFoundException("Genre not found"));
        }

        final List<Author> authors = request.getAuthors() == null ? null : getAuthors(request.getAuthors());

        book.applyPatch(currentVersion, request.getTitle(), request.getDescription(), photoURI, genre, authors,
                replica.getId());

        final Book updatedBook = bookRepository.save(book);
        bookEventsPublisher.sendBookUpdated(updatedBook);

        return updatedBook;
    }

    @Override
    @Transactional
    public Book removeBookPhoto(String isbn, long desiredVersion) {
        Book book = this.findByIsbn(isbn);
        String photoFile;
        try {
            photoFile = book.getPhoto().getPhotoFile();
        } catch (NullPointerException e) {
            throw new NotFoundException("Book did not have a photo assigned to it.");
        }

        book.removePhoto(desiredVersion, replica.getId());

        final Book updatedBook = bookRepository.save(book);
        photoRepository.deleteByPhotoFile(photoFile);
        bookEventsPublisher.sendBookUpdated(updatedBook);

        return updatedBook;
    }

    public Book findByIsbn(String isbn) {
        return this.bookRepository.findByIsbn(isbn).orElseThrow(() -> new NotFoundException(Book.class, isbn));
    }



    private List<Author> getAuthors(List<Long> authorNumbers) {

        List<Author> authors = new ArrayList<>();
        for (Long authorNumber : authorNumbers) {
            authors.add(authorRepository.findByAuthorNumber(authorNumber)
                    .orElseThrow(() -> new NotFoundException(Author.class, authorNumber)));
        }

        return authors;
    }

}
