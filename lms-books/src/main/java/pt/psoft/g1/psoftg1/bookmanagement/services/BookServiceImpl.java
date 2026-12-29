package pt.psoft.g1.psoftg1.bookmanagement.services;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.PropertySource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.springframework.web.multipart.MultipartFile;
import pt.psoft.g1.psoftg1.authormanagement.model.Author;
import pt.psoft.g1.psoftg1.bookmanagement.model.*;
import pt.psoft.g1.psoftg1.bookmanagement.publishers.BookEventsPublisher;
import pt.psoft.g1.psoftg1.bookmanagement.repositories.BookRepository;
import lombok.RequiredArgsConstructor;
import pt.psoft.g1.psoftg1.genremanagement.repositories.GenreRepository;
import pt.psoft.g1.psoftg1.authormanagement.repositories.AuthorRepository;
import pt.psoft.g1.psoftg1.exceptions.ConflictException;
import pt.psoft.g1.psoftg1.exceptions.NotFoundException;
import pt.psoft.g1.psoftg1.replication.ReplicaIdentity;
import pt.psoft.g1.psoftg1.genremanagement.model.Genre;
import pt.psoft.g1.psoftg1.shared.repositories.PhotoRepository;
import pt.psoft.g1.psoftg1.shared.services.Page;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@PropertySource({ "classpath:config/library.properties" })
public class BookServiceImpl implements BookService {

    private final BookRepository bookRepository;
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
        newBook.setChangeStamp(replica.newChangeStamp());

        final Book savedBook = bookRepository.save(newBook);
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

        book.applyPatch(currentVersion, request.getTitle(), request.getDescription(), photoURI, genre, authors);
        book.setChangeStamp(replica.newChangeStamp());

        final Book updatedBook = bookRepository.saveAndFlush(book);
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

        book.removePhoto(desiredVersion);
        book.setChangeStamp(replica.newChangeStamp());

        final Book updatedBook = bookRepository.saveAndFlush(book);
        photoRepository.deleteByPhotoFile(photoFile);
        bookEventsPublisher.sendBookUpdated(updatedBook);

        return updatedBook;
    }

    @Override
    public List<Book> findByGenre(String genre) {
        return this.bookRepository.findByGenre(genre);
    }

    public List<Book> findByTitle(String title) {
        return bookRepository.findByTitle(title);
    }

    @Override
    public List<Book> findByAuthorName(String authorName) {
        return bookRepository.findByAuthorName(authorName + "%");
    }

    public Book findByIsbn(String isbn) {
        return this.bookRepository.findByIsbn(isbn).orElseThrow(() -> new NotFoundException(Book.class, isbn));
    }

    @Override
    public List<Book> searchBooks(Page page, SearchBooksQuery query) {
        if (page == null) {
            page = new Page(1, 10);
        }
        if (query == null) {
            query = new SearchBooksQuery("", "", "");
        }
        return bookRepository.searchBooks(page, query);
    }



    private List<Author> getAuthors(List<Long> authorNumbers) {

        List<Author> authors = new ArrayList<>();
        for (Long authorNumber : authorNumbers) {

            Optional<Author> temp = authorRepository.findByAuthorNumber(authorNumber);
            if (temp.isEmpty()) {
                continue;
            }

            Author author = temp.get();
            authors.add(author);
        }

        return authors;
    }

}
