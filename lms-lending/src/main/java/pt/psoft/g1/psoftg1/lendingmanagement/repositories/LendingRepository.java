package pt.psoft.g1.psoftg1.lendingmanagement.repositories;

import org.springframework.data.domain.Pageable;
import pt.psoft.g1.psoftg1.lendingmanagement.model.Lending;
import pt.psoft.g1.psoftg1.shared.services.Page;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface LendingRepository {
    Optional<Lending> findByLendingNumber(String lendingNumber);
    List<Lending> listByReaderNumberAndIsbn(String readerNumber, String isbn);
    List<Lending> listOutstandingByReaderNumber(String readerNumber);
    Double getAverageDuration();
    Double getAvgLendingDurationByIsbn(String isbn);


    List<Lending> getOverdue(Page page);
    List<Lending> searchLendings(Page page, String readerNumber, String isbn, Boolean returned, LocalDate startDate, LocalDate endDate);

    List<Lending> findAllAfter(String lendingNumber, Pageable limit);

    Lending save(Lending lending);

    Lending saveAndFlush(Lending lending);

    void overwriteVersion(String lendingNumber, Long version);

    void delete(Lending lending);

}
