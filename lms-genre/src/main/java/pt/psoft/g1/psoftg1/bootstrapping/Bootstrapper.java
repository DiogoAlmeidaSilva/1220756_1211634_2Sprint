package pt.psoft.g1.psoftg1.bootstrapping;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import pt.psoft.g1.psoftg1.genremanagement.model.Genre;
import pt.psoft.g1.psoftg1.genremanagement.repositories.GenreRepository;

import java.util.List;

/**
 * Seeds the same genres used by the lms-books bootstrapper.
 */
@Component
@RequiredArgsConstructor
@Profile("bootstrap")
public class Bootstrapper implements CommandLineRunner {

    private static final List<String> GENRES = List.of("Fantasia", "Informação", "Romance", "Infantil", "Thriller");

    private final GenreRepository genreRepository;

    @Override
    @Transactional
    public void run(final String... args) {
        for (String name : GENRES) {
            if (genreRepository.findByString(name).isEmpty()) {
                genreRepository.save(new Genre(name));
            }
        }
    }
}
