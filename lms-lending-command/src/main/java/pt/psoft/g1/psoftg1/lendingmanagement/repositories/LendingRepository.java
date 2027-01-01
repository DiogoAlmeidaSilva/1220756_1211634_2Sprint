package pt.psoft.g1.psoftg1.lendingmanagement.repositories;

import org.springframework.data.domain.Pageable;
import pt.psoft.g1.psoftg1.lendingmanagement.model.Lending;

import java.util.List;
import java.util.Optional;

public interface LendingRepository {
    Optional<Lending> findByLendingNumber(String lendingNumber);
    List<Lending> listOutstandingByReaderNumber(String readerNumber);

    List<Lending> findAllAfter(String lendingNumber, Pageable limit);

    Lending save(Lending lending);

    Lending saveAndFlush(Lending lending);

    void overwriteVersion(String lendingNumber, Long version);

    void delete(Lending lending);

}
