package pt.psoft.g1.psoftg1.lendingmanagement.services;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pt.psoft.g1.psoftg1.exceptions.NotFoundException;
import pt.psoft.g1.psoftg1.lendingmanagement.model.LendingReadModel;
import pt.psoft.g1.psoftg1.lendingmanagement.repositories.LendingReadRepository;
import pt.psoft.g1.psoftg1.shared.services.Page;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;

/**
 * CQRS - Query side. Only reads and never changes state.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class LendingQueryService {

    private final LendingReadRepository lendingReadRepo;

    public LendingReadModel getLending(final String lendingNumber) {
        return lendingReadRepo.findById(lendingNumber)
                .orElseThrow(() -> new NotFoundException("Lending " + lendingNumber + " not found"));
    }

    public Double getAverageDuration() {
        return round(lendingReadRepo.getAverageDuration());
    }

    public Double getAvgLendingDurationByIsbn(final String isbn) {
        return round(lendingReadRepo.getAvgLendingDurationByIsbn(isbn));
    }

    public List<LendingReadModel> getOverdue(Page page) {
        if (page == null) {
            page = new Page(1, 10);
        }
        return lendingReadRepo.getOverdue(page);
    }

    public List<LendingReadModel> searchLendings(Page page, SearchLendingQuery query) {
        if (page == null) {
            page = new Page(1, 10);
        }
        if (query == null) {
            query = new SearchLendingQuery("", "", null, LocalDate.now().minusDays(10L).toString(), null);
        }
        return lendingReadRepo.searchLendings(page, query.getReaderNumber(), query.getIsbn(), query.getReturned(),
                date(query.getStartDate()), date(query.getEndDate()));
    }

    private static LocalDate date(final String value) {
        try {
            return value == null ? null : LocalDate.parse(value);
        } catch (final DateTimeParseException e) {
            throw new IllegalArgumentException("Expected format is YYYY-MM-DD");
        }
    }

    private static Double round(final Double average) {
        return average == null ? 0.0 : Double.valueOf(String.format(Locale.US, "%.1f", average));
    }
}
