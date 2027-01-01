package pt.psoft.g1.psoftg1.readermanagement.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import pt.psoft.g1.psoftg1.readermanagement.model.Reader;

import java.util.List;
import java.util.Optional;

public interface ReaderRepository extends JpaRepository<Reader, String>, ReaderSearchRepository {

    /**
     * Two command replicas can register the same username before they receive each other's event. Uses the same reader
     * as the command.
     */
    Optional<Reader> findFirstByUsernameOrderByReaderNumber(String username);

    List<Reader> findByPhoneNumberOrderByReaderNumber(String phoneNumber);

    List<Reader> findByFullNameContainsOrderByReaderNumber(String name);

    List<Reader> findAllByOrderByReaderNumber();
}
