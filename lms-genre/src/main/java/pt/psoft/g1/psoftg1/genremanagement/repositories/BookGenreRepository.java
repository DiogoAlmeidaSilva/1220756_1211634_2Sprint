package pt.psoft.g1.psoftg1.genremanagement.repositories;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import pt.psoft.g1.psoftg1.genremanagement.model.BookGenre;
import pt.psoft.g1.psoftg1.genremanagement.services.GenreBookCountDTO;

import java.util.Optional;

public interface BookGenreRepository {

    Optional<BookGenre> findByIsbn(String isbn);

    BookGenre save(BookGenre bookGenre);

    void delete(BookGenre bookGenre);

    Page<GenreBookCountDTO> findTopGenreByBookCount(Pageable pageable);
}
