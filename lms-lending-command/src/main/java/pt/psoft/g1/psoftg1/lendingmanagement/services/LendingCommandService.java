package pt.psoft.g1.psoftg1.lendingmanagement.services;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.PropertySource;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pt.psoft.g1.psoftg1.bookmanagement.model.BookCopy;
import pt.psoft.g1.psoftg1.bookmanagement.repositories.BookCopyRepository;
import pt.psoft.g1.psoftg1.bookmanagement.repositories.BookRepository;
import pt.psoft.g1.psoftg1.exceptions.LendingForbiddenException;
import pt.psoft.g1.psoftg1.exceptions.NotFoundException;
import pt.psoft.g1.psoftg1.lendingmanagement.model.Fine;
import pt.psoft.g1.psoftg1.lendingmanagement.model.Lending;
import pt.psoft.g1.psoftg1.lendingmanagement.model.LendingStatus;
import pt.psoft.g1.psoftg1.lendingmanagement.publishers.LendingEventsPublisher;
import pt.psoft.g1.psoftg1.lendingmanagement.repositories.FineRepository;
import pt.psoft.g1.psoftg1.lendingmanagement.repositories.LendingRepository;
import pt.psoft.g1.psoftg1.readermanagement.repositories.ReaderRepository;
import pt.psoft.g1.psoftg1.replication.ReplicaIdentity;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * CQRS - Command side. Validates the business rules, changes the write model and publishes an event, with which the query
 * side (lms-lending-query) updates its read model.
 */
@Service
@RequiredArgsConstructor
@PropertySource({"classpath:config/library.properties"})
public class LendingCommandService {
    private final LendingRepository lendingRepository;
    private final FineRepository fineRepository;
    private final BookRepository bookRepository;
    private final BookCopyRepository bookCopyRepository;
    private final ReaderRepository readerRepository;
    private final LendingEventsPublisher lendingEventsPublisher;
    private final ReplicaIdentity replica;

    @Value("${lendingDurationInDays}")
    private int lendingDurationInDays;
    @Value("${fineValuePerDayInCents}")
    private int fineValuePerDayInCents;

    @Transactional
    public Lending create(final CreateLendingCommand command) {
        // locked first, so that two simultaneous requests do not choose the same copy
        final var b = bookRepository.findAndLockByIsbn(command.isbn())
                .orElseThrow(() -> new NotFoundException("Book not found"));

        //Business rule: cannot create a lending if user has lost a book.
        if (lendingRepository.existsByReaderDetailsReaderNumberAndStatus(command.readerNumber(), LendingStatus.LOST)) {
            throw new LendingForbiddenException("Reader is blocked because of a lost book");
        }

        int count = 0;

        Iterable<Lending> lendingList = lendingRepository.listOutstandingByReaderNumber(command.readerNumber());
        for (Lending lending : lendingList) {
            //Business rule: cannot create a lending if user has late outstanding books to return.
            if (lending.getDaysDelayed() > 0) {
                throw new LendingForbiddenException("Reader has book(s) past their due date");
            }
            count++;
            //Business rule: cannot create a lending if user already has 3 outstanding books to return.
            if (count >= 3) {
                throw new LendingForbiddenException("Reader has three books outstanding already");
            }
        }

        final var r = readerRepository.findByReaderNumber(command.readerNumber())
                .orElseThrow(() -> new NotFoundException("Reader not found"));

        //Business rule: cannot create a lending if all the copies are lent or lost.
        final List<BookCopy> available = bookCopyRepository.findAvailable(command.isbn());
        if (available.isEmpty()) {
            throw new LendingForbiddenException("Book has no available copies");
        }
        // any of them, so that different replicas rarely choose the same copy before they synchronize
        final BookCopy copy = available.get(ThreadLocalRandom.current().nextInt(available.size()));

        final Lending l = new Lending(b, r, copy.getBookCopyId(), lendingDurationInDays, fineValuePerDayInCents);
        l.setChangeStamp(replica.newChangeStamp());

        final Lending savedLending = lendingRepository.saveAndFlush(l);
        lendingEventsPublisher.sendLendingCreated(savedLending);
        return savedLending;
    }

    @Transactional
    public Lending returnLending(final ReturnLendingCommand command) {
        final Lending lending = lendingRepository.findByLendingNumber(command.lendingNumber())
                .orElseThrow(() -> new NotFoundException(Lending.class, command.lendingNumber()));

        //Business rule: only the reader of the lending can return it.
        if (!lending.getReaderDetails().getUsername().equals(command.readerUsername())) {
            throw new AccessDeniedException("Reader does not have permission to edit this lending");
        }

        lending.setReturned(command.desiredVersion(), command.commentary());
        lending.setChangeStamp(replica.newChangeStamp());

        if(lending.getDaysDelayed() > 0){
            final var fine = new Fine(lending);
            fineRepository.save(fine);
        }

        final Lending returnedLending = lendingRepository.saveAndFlush(lending);
        lendingEventsPublisher.sendLendingReturned(returnedLending);
        return returnedLending;
    }

    @Transactional
    public Lending reportLoss(final String lendingNumber) {
        final Lending lending = lendingRepository.findByLendingNumber(lendingNumber)
                .orElseThrow(() -> new NotFoundException(Lending.class, lendingNumber));

        lending.markAsLost();
        lending.setChangeStamp(replica.newChangeStamp());

        if (lending.getDaysDelayed() > 0) {
            fineRepository.save(new Fine(lending));
        }

        final Lending lostLending = lendingRepository.saveAndFlush(lending);
        lendingEventsPublisher.sendLendingLost(lostLending);
        return lostLending;
    }
}
