package pt.psoft.g1.psoftg1.readermanagement.repositories;

import jakarta.validation.constraints.NotNull;
import org.springframework.data.domain.Pageable;
import org.springframework.data.repository.query.Param;
import pt.psoft.g1.psoftg1.genremanagement.model.Genre;
import pt.psoft.g1.psoftg1.readermanagement.model.ReaderDetails;

import java.util.List;
import java.util.Optional;

/**
 *
 */
public interface ReaderRepository {
    Optional<ReaderDetails> findByReaderNumber(@Param("readerNumber") @NotNull String readerNumber);
    Optional<ReaderDetails> findByUsername(@Param("username") @NotNull String username);
    Optional<ReaderDetails> findByUsernameWithAccount(String username);
    Optional<ReaderDetails> findByPendingAccountId(Long accountId);
    Optional<ReaderDetails> findByPendingClosureId(String closureId);
    List<ReaderDetails> findByClosureSentAtLessThanEqual(Long limit);
    void delete(ReaderDetails readerDetails);
    ReaderDetails save(ReaderDetails readerDetails);
    /** Stops the changes to these readers until the end of the transaction. */
    List<ReaderDetails> lockByInterest(Genre genre);
    List<ReaderDetails> findAllAfter(String readerNumber, Pageable limit);
}
