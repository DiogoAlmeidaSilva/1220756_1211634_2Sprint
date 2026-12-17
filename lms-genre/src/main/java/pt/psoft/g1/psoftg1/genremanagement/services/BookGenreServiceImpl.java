package pt.psoft.g1.psoftg1.genremanagement.services;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pt.psoft.g1.psoftg1.genremanagement.api.BookViewAMQP;
import pt.psoft.g1.psoftg1.genremanagement.model.BookGenre;
import pt.psoft.g1.psoftg1.genremanagement.model.Genre;
import pt.psoft.g1.psoftg1.genremanagement.repositories.BookGenreRepository;
import pt.psoft.g1.psoftg1.genremanagement.repositories.GenreRepository;

@Service
@RequiredArgsConstructor
public class BookGenreServiceImpl implements BookGenreService {

    private final BookGenreRepository bookGenreRepository;
    private final GenreRepository genreRepository;

    @Override
    @Transactional
    public void onBookCreated(BookViewAMQP book) {
        ensureGenreExists(book.getGenre());
        if (bookGenreRepository.findByIsbn(book.getIsbn()).isEmpty()) {
            bookGenreRepository.save(new BookGenre(book.getIsbn(), book.getGenre()));
        }
    }

    @Override
    @Transactional
    public void onBookUpdated(BookViewAMQP book) {
        ensureGenreExists(book.getGenre());
        final BookGenre bookGenre = bookGenreRepository.findByIsbn(book.getIsbn())
                .orElseGet(() -> new BookGenre(book.getIsbn(), book.getGenre()));
        bookGenre.setGenre(book.getGenre());
        bookGenreRepository.save(bookGenre);
    }

    @Override
    @Transactional
    public void onBookDeleted(BookViewAMQP book) {
        bookGenreRepository.findByIsbn(book.getIsbn()).ifPresent(bookGenreRepository::delete);
    }

    private void ensureGenreExists(String genre) {
        if (genre != null && !genre.isBlank() && genreRepository.findByString(genre).isEmpty()) {
            genreRepository.save(new Genre(genre));
        }
    }
}
