package pt.psoft.g1.psoftg1.genremanagement.services;

import pt.psoft.g1.psoftg1.genremanagement.api.GenreViewAMQP;
import pt.psoft.g1.psoftg1.genremanagement.model.Genre;

import java.util.List;
import java.util.Optional;

public interface GenreService {

    Iterable<Genre> findAll();

    Optional<Genre> findByString(String name);

    /** Creates a genre from a REST request and publishes a GENRE_CREATED event. */
    Genre create(CreateGenreRequest request);

    /** Stores a genre received from another instance (no event is published). */
    Genre create(GenreViewAMQP genreViewAMQP);

    List<GenreBookCountDTO> findTopGenreByBooks();
}
