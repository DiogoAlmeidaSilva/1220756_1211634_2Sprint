package pt.psoft.g1.psoftg1.lendingmanagement.repositories;

import pt.psoft.g1.psoftg1.lendingmanagement.model.LendingReadModel;
import pt.psoft.g1.psoftg1.shared.services.Page;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * CQRS - Repository of the read model.
 */
public interface LendingReadRepository {

    <S extends LendingReadModel> S save(S lending);

    Optional<LendingReadModel> findById(String lendingNumber);

    Double getAverageDuration();

    Double getAvgLendingDurationByIsbn(String isbn);

    List<LendingReadModel> getOverdue(Page page);

    List<LendingReadModel> searchLendings(Page page, String readerNumber, String isbn, Boolean returned,
            LocalDate startDate, LocalDate endDate);
}
