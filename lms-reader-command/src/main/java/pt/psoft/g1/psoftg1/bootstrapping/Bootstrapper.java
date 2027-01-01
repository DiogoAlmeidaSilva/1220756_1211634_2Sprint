package pt.psoft.g1.psoftg1.bootstrapping;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import pt.psoft.g1.psoftg1.genremanagement.model.Genre;
import pt.psoft.g1.psoftg1.genremanagement.repositories.GenreRepository;
import pt.psoft.g1.psoftg1.genremanagement.services.GenreMergeService;
import pt.psoft.g1.psoftg1.readermanagement.model.ReaderDetails;
import pt.psoft.g1.psoftg1.readermanagement.model.ReaderNumber;
import pt.psoft.g1.psoftg1.readermanagement.repositories.ReaderRepository;
import pt.psoft.g1.psoftg1.shared.services.ForbiddenNameService;

import java.util.List;

@Component
@RequiredArgsConstructor
@Profile("bootstrap")
@Order(2)
public class Bootstrapper implements CommandLineRunner {
    private final GenreRepository genreRepository;
    private final GenreMergeService genreMergeService;
    private final ReaderRepository readerRepository;
    private final ForbiddenNameService forbiddenNameService;

    @Override
    @Transactional
    public void run(final String... args) {
        createGenres();
        createReader();
        forbiddenNameService.loadDataFromFile("forbiddenNames.txt");
    }

    private void createGenres() {
        for (String genre : List.of("Fantasia", "Informação", "Romance", "Infantil", "Thriller")) {
            if (genreRepository.findByName(genre).isEmpty())
                genreRepository.save(new Genre(genre));
        }
    }

    private void createReader() {
        final ReaderNumber number = new ReaderNumber(2024, 1);
        if (readerRepository.findByReaderNumber(number.toString()).isPresent())
            return;

        final List<Genre> interests = List.of(genreMergeService.findOrCreate("Fantasia"));
        final ReaderDetails manuel = new ReaderDetails(number, "manuel@gmail.com", "Manuel Sarapinto das Coives",
                "2000-01-01", "919191919", true, false, false, null, interests);
        readerRepository.save(manuel);
    }
}
