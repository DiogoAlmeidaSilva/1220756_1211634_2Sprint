package pt.psoft.g1.psoftg1.readermanagement.repositories;

import org.springframework.data.domain.Pageable;
import pt.psoft.g1.psoftg1.readermanagement.model.ReaderDetails;

import java.util.List;
import java.util.Optional;

public interface ReaderRepository {

    Optional<ReaderDetails> findByReaderNumber(String readerNumber);

    Optional<ReaderDetails> findByUsername(String username);

    List<ReaderDetails> findAllAfter(String readerNumber, Pageable limit);

    ReaderDetails save(ReaderDetails reader);
}
