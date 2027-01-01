package pt.psoft.g1.psoftg1.genremanagement.repositories;

import pt.psoft.g1.psoftg1.genremanagement.model.Genre;

import java.util.Collection;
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

    /**
     * Makes the merges of these genres wait until the end of the transaction. Needed before finding more than one genre,
     * because it always locks them in the same order as a merge.
     */
    List<Genre> lockForUse(Collection<String> genreNames);

    List<Genre> findMerged();

    Genre save(Genre genre);
}
