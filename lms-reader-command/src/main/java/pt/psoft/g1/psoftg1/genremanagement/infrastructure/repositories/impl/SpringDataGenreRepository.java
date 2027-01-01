package pt.psoft.g1.psoftg1.genremanagement.infrastructure.repositories.impl;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.CrudRepository;
import org.springframework.data.repository.query.Param;
import pt.psoft.g1.psoftg1.genremanagement.model.Genre;
import pt.psoft.g1.psoftg1.genremanagement.repositories.GenreRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface SpringDataGenreRepository extends GenreRepository, CrudRepository<Genre, Long> {
    // The lock makes a concurrent merge wait, so that nothing is left in a genre that was merged meanwhile
    @Override
    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("SELECT g FROM Genre g WHERE g.genre = :genreName AND g.mergedInto IS NULL")
    Optional<Genre> findByString(@Param("genreName") String genreName);

    @Override
    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("SELECT g FROM Genre g WHERE g.genre = :genreName")
    Optional<Genre> findByName(@Param("genreName") String genreName);

    // Always in the same order, so that two merges cannot block each other
    @Override
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT g FROM Genre g WHERE g.genre IN :genreNames ORDER BY g.genre")
    List<Genre> lockByNames(@Param("genreNames") List<String> genreNames);

    @Override
    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("SELECT g FROM Genre g WHERE g.genre IN :genreNames ORDER BY g.genre")
    List<Genre> lockForUse(@Param("genreNames") Collection<String> genreNames);

    @Override
    @Query("SELECT g FROM Genre g WHERE g.mergedInto IS NOT NULL")
    List<Genre> findMerged();
}
