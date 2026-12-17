package pt.psoft.g1.psoftg1.genremanagement.infrastructure.repositories.impl;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.CrudRepository;
import pt.psoft.g1.psoftg1.genremanagement.model.BookGenre;
import pt.psoft.g1.psoftg1.genremanagement.repositories.BookGenreRepository;
import pt.psoft.g1.psoftg1.genremanagement.services.GenreBookCountDTO;

import java.util.Optional;

public interface SpringDataBookGenreRepository extends BookGenreRepository, CrudRepository<BookGenre, Long> {

    @Override
    Optional<BookGenre> findByIsbn(String isbn);

    @Override
    @Query(value = "SELECT new pt.psoft.g1.psoftg1.genremanagement.services.GenreBookCountDTO(b.genre, COUNT(b)) "
            + "FROM BookGenre b GROUP BY b.genre ORDER BY COUNT(b) DESC",
            countQuery = "SELECT COUNT(DISTINCT b.genre) FROM BookGenre b")
    Page<GenreBookCountDTO> findTopGenreByBookCount(Pageable pageable);
}
