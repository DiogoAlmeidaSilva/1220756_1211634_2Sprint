package pt.psoft.g1.psoftg1.lendingmanagement.services;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pt.psoft.g1.psoftg1.lendingmanagement.api.BookViewAMQP;
import pt.psoft.g1.psoftg1.lendingmanagement.api.LendingViewAMQP;
import pt.psoft.g1.psoftg1.lendingmanagement.api.ReaderViewAMQP;
import pt.psoft.g1.psoftg1.lendingmanagement.model.BookReadModel;
import pt.psoft.g1.psoftg1.lendingmanagement.model.LendingReadModel;
import pt.psoft.g1.psoftg1.lendingmanagement.model.LendingStatus;
import pt.psoft.g1.psoftg1.lendingmanagement.model.ReaderReadModel;
import pt.psoft.g1.psoftg1.lendingmanagement.repositories.BookReadRepository;
import pt.psoft.g1.psoftg1.lendingmanagement.repositories.LendingReadRepository;
import pt.psoft.g1.psoftg1.lendingmanagement.repositories.ReaderReadRepository;
import pt.psoft.g1.psoftg1.replication.ChangeStamp;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Optional;
import java.util.UUID;

/**
 * Updates the read model with the data received from the other services. Data older than what the read model already has
 * is ignored, because events may be repeated or arrive out of order.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class LendingProjection {

    private final LendingReadRepository lendingReadRepo;
    private final BookReadRepository bookReadRepo;
    private final ReaderReadRepository readerReadRepo;

    public void apply(final BookViewAMQP book) {
        final BookReadModel received = new BookReadModel(required(book.isbn(), "isbn"), required(book.title(), "title"),
                book.version(), new ChangeStamp(book.modifiedAt(), book.modifiedBy()));
        final Optional<BookReadModel> existing = bookReadRepo.findById(received.getIsbn());
        if (existing.isEmpty() || received.isNewerThan(existing.get())) {
            bookReadRepo.save(received);
        }
    }

    public void apply(final ReaderViewAMQP reader) {
        final ReaderReadModel received = new ReaderReadModel(required(reader.readerNumber(), "readerNumber"),
                required(reader.username(), "username"), reader.version(),
                new ChangeStamp(reader.modifiedAt(), reader.modifiedBy()));
        final Optional<ReaderReadModel> existing = readerReadRepo.findById(received.getReaderNumber());
        if (existing.isEmpty() || received.isNewerThan(existing.get())) {
            readerReadRepo.save(received);
        }
    }

    public void apply(final LendingViewAMQP lending) {
        final LendingStatus status = status(lending);
        if (status == LendingStatus.LOST) {
            required(lending.getBookCopyId(), "bookCopyId");
            required(lending.getLostDate(), "lostDate");
        }
        final LendingReadModel received = new LendingReadModel(required(lending.getLendingNumber(), "lendingNumber"),
                findOrCreateBook(lending), findOrCreateReader(lending),
                date(required(lending.getStartDate(), "startDate")), date(required(lending.getLimitDate(), "limitDate")),
                date(lending.getReturnedDate()), status,
                lending.getBookCopyId() == null ? null : UUID.fromString(lending.getBookCopyId()),
                date(lending.getLostDate()), lending.getFineValuePerDayInCents(),
                required(lending.getVersion(), "version"),
                new ChangeStamp(lending.getModifiedAt(), lending.getModifiedBy()));
        final Optional<LendingReadModel> existing = lendingReadRepo.findById(received.getLendingNumber());
        if (existing.isEmpty() || received.isNewerThan(existing.get())) {
            lendingReadRepo.save(received);
        }
    }

    // the lending may arrive before the events of its book and reader, which later replace these

    private BookReadModel findOrCreateBook(final LendingViewAMQP lending) {
        return bookReadRepo.findById(required(lending.getIsbn(), "isbn")).orElseGet(() -> bookReadRepo
                .save(new BookReadModel(lending.getIsbn(), required(lending.getBookTitle(), "bookTitle"), null, null)));
    }

    private ReaderReadModel findOrCreateReader(final LendingViewAMQP lending) {
        return readerReadRepo.findById(required(lending.getReaderNumber(), "readerNumber"))
                .orElseGet(() -> readerReadRepo.save(new ReaderReadModel(lending.getReaderNumber(),
                        required(lending.getReaderUsername(), "readerUsername"), null, null)));
    }

    private static LendingStatus status(final LendingViewAMQP lending) {
        if (lending.getStatus() != null) {
            return LendingStatus.valueOf(lending.getStatus());
        }
        return lending.getReturnedDate() == null ? LendingStatus.ACTIVE : LendingStatus.RETURNED;
    }

    private static <T> T required(final T value, final String field) {
        if (value == null) {
            throw new IllegalArgumentException("Missing " + field);
        }
        return value;
    }

    private static LocalDate date(final String value) {
        try {
            return value == null ? null : LocalDate.parse(value);
        } catch (final DateTimeParseException ex) {
            throw new IllegalArgumentException("Invalid date " + value, ex);
        }
    }
}
