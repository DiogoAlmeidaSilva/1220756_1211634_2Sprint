package pt.psoft.g1.psoftg1.genremanagement.repositories;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import pt.psoft.g1.psoftg1.bookmanagement.services.GenreBookCountDTO;
import pt.psoft.g1.psoftg1.genremanagement.model.Genre;
import pt.psoft.g1.psoftg1.genremanagement.services.GenreLendingsDTO;
import pt.psoft.g1.psoftg1.genremanagement.services.GenreLendingsPerMonthDTO;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface GenreRepository {

    Iterable<Genre> findAll();

    /** Only finds genres in use, not the ones merged into another. */
    Optional<Genre> findByString(String genreName);

    /** Also finds the genres merged into another. */
    Optional<Genre> findByName(String genreName);

    /** Stops the changes that use these genres until the end of the transaction. */
    List<Genre> lockByNames(List<String> genreNames);

    List<Genre> findMerged();

    Genre save(Genre genre);

//    Page<GenreBookCountDTO> findTop5GenreByBookCount(Pageable pageable);

//    List<GenreLendingsDTO> getAverageLendingsInMonth(LocalDate month, pt.psoft.g1.psoftg1.shared.services.Page page);

//    List<GenreLendingsPerMonthDTO> getLendingsPerMonthLastYearByGenre();

//    List<GenreLendingsPerMonthDTO> getLendingsAverageDurationPerMonth(LocalDate startDate, LocalDate endDate);

    void delete(Genre genre);
}
