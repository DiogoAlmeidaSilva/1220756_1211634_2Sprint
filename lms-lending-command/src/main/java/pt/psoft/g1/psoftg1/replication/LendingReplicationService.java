package pt.psoft.g1.psoftg1.replication;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pt.psoft.g1.psoftg1.bookmanagement.api.BookViewAMQP;
import pt.psoft.g1.psoftg1.bookmanagement.model.Book;
import pt.psoft.g1.psoftg1.bookmanagement.repositories.BookRepository;
import pt.psoft.g1.psoftg1.lendingmanagement.api.LendingViewAMQP;
import pt.psoft.g1.psoftg1.lendingmanagement.model.Fine;
import pt.psoft.g1.psoftg1.lendingmanagement.model.Lending;
import pt.psoft.g1.psoftg1.lendingmanagement.repositories.FineRepository;
import pt.psoft.g1.psoftg1.lendingmanagement.repositories.LendingRepository;
import pt.psoft.g1.psoftg1.readermanagement.api.MembershipAMQP;
import pt.psoft.g1.psoftg1.readermanagement.api.ReaderViewAMQP;
import pt.psoft.g1.psoftg1.readermanagement.model.Membership;
import pt.psoft.g1.psoftg1.readermanagement.model.ReaderDetails;
import pt.psoft.g1.psoftg1.readermanagement.repositories.ReaderRepository;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class LendingReplicationService {
    private final LendingRepository lendingRepository;
    private final FineRepository fineRepository;
    private final BookRepository bookRepository;
    private final ReaderRepository readerRepository;

    @Transactional
    public boolean apply(BookViewAMQP event) {
        final Book book = bookRepository.findByIsbn(event.getIsbn())
                .orElseGet(() -> new Book(event.getIsbn(), event.getTitle()));
        final ChangeStamp stamp = new ChangeStamp(event.getModifiedAt(), event.getModifiedBy());
        if (!ChangeStamp.isNewer(required(event.getVersion(), "version"), stamp, book.getSourceVersion(),
                book.getChangeStamp()))
            return false;

        book.replaceContent(event.getTitle(), event.getVersion(), stamp);
        bookRepository.save(book);
        return true;
    }

    @Transactional
    public boolean apply(ReaderViewAMQP event) {
        final ReaderDetails reader = readerRepository.findByReaderNumber(event.getReaderNumber())
                .orElseGet(() -> new ReaderDetails(event.getReaderNumber(), event.getUsername()));
        final ChangeStamp stamp = new ChangeStamp(event.getModifiedAt(), event.getModifiedBy());

        final boolean newContent = ChangeStamp.isNewer(required(event.getVersion(), "version"), stamp,
                reader.getSourceVersion(), reader.getChangeStamp());
        final boolean newMembership = replaceMembership(reader, event.getMembership());
        if (!newContent && !newMembership)
            return false;

        if (newContent)
            reader.replaceContent(event.getUsername(), event.getVersion(), stamp);
        readerRepository.save(reader);
        return true;
    }

    /**
     * Stores the membership of a reader that may still be unknown here.
     */
    @Transactional
    public void applyMembership(String readerNumber, String username, MembershipAMQP membership) {
        final ReaderDetails reader = readerRepository.findByReaderNumber(readerNumber)
                .orElseGet(() -> new ReaderDetails(readerNumber, username));
        replaceMembership(reader, membership);
        readerRepository.save(reader);
    }

    private static boolean replaceMembership(ReaderDetails reader, MembershipAMQP membership) {
        return membership != null && reader.replaceMembership(new Membership(membership.status(),
                membership.version(), new ChangeStamp(membership.modifiedAt(), membership.modifiedBy())));
    }

    /**
     * Copies a reader from another replica, which may only know it through a lending and so have no version for it.
     */
    @Transactional
    public void copy(ReaderViewAMQP reader) {
        if (reader.getVersion() != null)
            apply(reader);
        else
            applyMembership(reader.getReaderNumber(), reader.getUsername(), reader.getMembership());
    }

    @Transactional
    public boolean apply(LendingViewAMQP event) {
        final Long version = required(event.getVersion(), "version");
        final Optional<Lending> existing = lendingRepository.findByLendingNumber(event.getLendingNumber());
        final ChangeStamp stamp = new ChangeStamp(event.getModifiedAt(), event.getModifiedBy());
        if (existing.isPresent() && !ChangeStamp.isNewer(version, stamp, existing.get().getVersion(),
                existing.get().getChangeStamp()))
            return false;

        final Lending lending = existing.orElseGet(() -> Lending.withNumber(event.getLendingNumber(),
                findOrCreateBook(event), findOrCreateReader(event), requiredDate(event.getStartDate(), "startDate"),
                requiredDate(event.getLimitDate(), "limitDate"), event.getFineValuePerDayInCents()));
        lending.replaceReturn(date(event.getReturnedDate()), event.getCommentary());
        lending.setChangeStamp(stamp);
        lendingRepository.save(lending);
        updateFine(lending);
        lendingRepository.overwriteVersion(event.getLendingNumber(), version);
        return true;
    }

    private Book findOrCreateBook(LendingViewAMQP event) {
        return bookRepository.findByIsbn(event.getIsbn())
                .orElseGet(() -> bookRepository.save(new Book(event.getIsbn(), event.getBookTitle())));
    }

    private ReaderDetails findOrCreateReader(LendingViewAMQP event) {
        return readerRepository.findByReaderNumber(event.getReaderNumber()).orElseGet(
                () -> readerRepository.save(new ReaderDetails(event.getReaderNumber(), event.getReaderUsername())));
    }

    private void updateFine(Lending lending) {
        final Optional<Fine> fine = fineRepository.findByLendingNumber(lending.getLendingNumber());
        if (fine.isPresent())
            fine.get().recalculate();
        else if (lending.getReturnedDate() != null && lending.getDaysDelayed() > 0)
            fineRepository.save(new Fine(lending));
    }

    private static <T> T required(T value, String field) {
        if (value == null)
            throw new IllegalArgumentException("Missing " + field);
        return value;
    }

    private static LocalDate requiredDate(String value, String field) {
        return date(required(value, field));
    }

    private static LocalDate date(String value) {
        try {
            return value == null ? null : LocalDate.parse(value);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Invalid date " + value, e);
        }
    }
}
