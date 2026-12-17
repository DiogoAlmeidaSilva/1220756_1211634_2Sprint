package pt.psoft.g1.psoftg1.genremanagement.services;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pt.psoft.g1.psoftg1.exceptions.ConflictException;
import pt.psoft.g1.psoftg1.genremanagement.api.GenreViewAMQP;
import pt.psoft.g1.psoftg1.genremanagement.model.Genre;
import pt.psoft.g1.psoftg1.genremanagement.publishers.GenreEventsPublisher;
import pt.psoft.g1.psoftg1.genremanagement.repositories.BookGenreRepository;
import pt.psoft.g1.psoftg1.genremanagement.repositories.GenreRepository;

import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class GenreServiceImpl implements GenreService {

    private static final int TOP_GENRES = 5;

    private final GenreRepository genreRepository;
    private final BookGenreRepository bookGenreRepository;
    private final GenreEventsPublisher genreEventsPublisher;

    @Override
    public Iterable<Genre> findAll() {
        return genreRepository.findAll();
    }

    @Override
    public Optional<Genre> findByString(String name) {
        return genreRepository.findByString(name);
    }

    @Override
    @Transactional
    public Genre create(CreateGenreRequest request) {
        final String name = request.getGenre();
        if (genreRepository.findByString(name).isPresent()) {
            throw new ConflictException("Genre '" + name + "' already exists");
        }
        final Genre saved = genreRepository.save(new Genre(name));
        genreEventsPublisher.sendGenreCreated(saved);
        return saved;
    }

    @Override
    @Transactional
    public Genre create(GenreViewAMQP genreViewAMQP) {
        final String name = genreViewAMQP.getGenre();
        return genreRepository.findByString(name)
                .orElseGet(() -> genreRepository.save(new Genre(name)));
    }

    @Override
    public List<GenreBookCountDTO> findTopGenreByBooks() {
        return bookGenreRepository.findTopGenreByBookCount(PageRequest.of(0, TOP_GENRES)).getContent();
    }
}
