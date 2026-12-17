package pt.psoft.g1.psoftg1.genremanagement.services;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import pt.psoft.g1.psoftg1.exceptions.ConflictException;
import pt.psoft.g1.psoftg1.genremanagement.api.GenreViewAMQP;
import pt.psoft.g1.psoftg1.genremanagement.model.Genre;
import pt.psoft.g1.psoftg1.genremanagement.publishers.GenreEventsPublisher;
import pt.psoft.g1.psoftg1.genremanagement.repositories.BookGenreRepository;
import pt.psoft.g1.psoftg1.genremanagement.repositories.GenreRepository;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class GenreServiceImplTest {

    private GenreRepository genreRepository;
    private GenreEventsPublisher publisher;
    private GenreServiceImpl service;

    @BeforeEach
    void setUp() {
        genreRepository = Mockito.mock(GenreRepository.class);
        publisher = Mockito.mock(GenreEventsPublisher.class);
        service = new GenreServiceImpl(genreRepository, Mockito.mock(BookGenreRepository.class), publisher);
        when(genreRepository.save(any(Genre.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void createSavesAndPublishesEvent() {
        when(genreRepository.findByString("Terror")).thenReturn(Optional.empty());

        Genre created = service.create(new CreateGenreRequest("Terror"));

        assertEquals("Terror", created.getGenre());
        verify(genreRepository).save(any(Genre.class));
        verify(publisher).sendGenreCreated(created);
    }

    @Test
    void createFailsWhenGenreAlreadyExists() {
        when(genreRepository.findByString("Terror")).thenReturn(Optional.of(new Genre("Terror")));

        assertThrows(ConflictException.class, () -> service.create(new CreateGenreRequest("Terror")));
        verify(genreRepository, never()).save(any());
        verifyNoInteractions(publisher);
    }

    @Test
    void createFromAmqpIsIdempotentAndDoesNotPublish() {
        Genre existing = new Genre("Terror");
        when(genreRepository.findByString("Terror")).thenReturn(Optional.of(existing));

        Genre result = service.create(new GenreViewAMQP("Terror"));

        assertSame(existing, result);
        verify(genreRepository, never()).save(any());
        verifyNoInteractions(publisher);
    }
}
