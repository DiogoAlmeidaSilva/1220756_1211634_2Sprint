package pt.psoft.g1.psoftg1.readermanagement.infrastructure.repositories.impl;

import jakarta.persistence.LockModeType;
import jakarta.validation.constraints.NotNull;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pt.psoft.g1.psoftg1.genremanagement.model.Genre;
import pt.psoft.g1.psoftg1.readermanagement.model.ReaderDetails;
import pt.psoft.g1.psoftg1.readermanagement.repositories.ReaderRepository;

import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Optional;


public interface SpringDataReaderRepositoryImpl extends ReaderRepository, JpaRepository<ReaderDetails, Long> {
    @Override
    @Query("SELECT r " +
            "FROM ReaderDetails r " +
            "WHERE r.readerNumber.readerNumber = :readerNumber")
    Optional<ReaderDetails> findByReaderNumber(@Param("readerNumber") @NotNull String readerNumber);

    /**
     * Two replicas can register the same username before they receive each other's event. Every replica then uses the
     * same reader.
     */
    @Override
    default Optional<ReaderDetails> findByUsername(String username) {
        return findFirstByUsernameOrderByReaderNumberReaderNumber(username);
    }

    Optional<ReaderDetails> findFirstByUsernameOrderByReaderNumberReaderNumber(String username);

    @Override
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM ReaderDetails r WHERE :genre MEMBER OF r.interestList")
    List<ReaderDetails> lockByInterest(@Param("genre") Genre genre);

    @Override
    default Optional<ReaderDetails> findByUsernameWithAccount(String username) {
        return findFirstByUsernameAndPendingAccountIdIsNullOrderByReaderNumberReaderNumber(username);
    }

    Optional<ReaderDetails> findFirstByUsernameAndPendingAccountIdIsNullOrderByReaderNumberReaderNumber(
            String username);

    @Override
    @Query("SELECT r FROM ReaderDetails r WHERE r.readerNumber.readerNumber > :readerNumber "
            + "AND r.pendingAccountId IS NULL ORDER BY r.readerNumber.readerNumber")
    List<ReaderDetails> findAllAfter(@Param("readerNumber") String readerNumber, Pageable limit);
}
