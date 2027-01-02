package pt.psoft.g1.psoftg1.lendingmanagement.services;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.PropertySource;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pt.psoft.g1.psoftg1.bookmanagement.repositories.BookRepository;
import pt.psoft.g1.psoftg1.exceptions.LendingForbiddenException;
import pt.psoft.g1.psoftg1.exceptions.NotFoundException;
import pt.psoft.g1.psoftg1.lendingmanagement.model.Fine;
import pt.psoft.g1.psoftg1.lendingmanagement.model.Lending;
import pt.psoft.g1.psoftg1.lendingmanagement.publishers.LendingEventsPublisher;
import pt.psoft.g1.psoftg1.lendingmanagement.repositories.FineRepository;
import pt.psoft.g1.psoftg1.lendingmanagement.repositories.LendingRepository;
import pt.psoft.g1.psoftg1.readermanagement.repositories.ReaderRepository;
import pt.psoft.g1.psoftg1.replication.ReplicaIdentity;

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
    private final ReaderRepository readerRepository;
    private final LendingEventsPublisher lendingEventsPublisher;
    private final ReplicaIdentity replica;

    @Value("${lendingDurationInDays}")
    private int lendingDurationInDays;
    @Value("${fineValuePerDayInCents}")
    private int fineValuePerDayInCents;

    @Transactional
    public Lending create(final CreateLendingCommand command) {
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

        final var b = bookRepository.findByIsbn(command.isbn())
                .orElseThrow(() -> new NotFoundException("Book not found"));
        final var r = readerRepository.findByReaderNumber(command.readerNumber())
                .orElseThrow(() -> new NotFoundException("Reader not found"));
        //Business rule: cannot create a lending if the membership is closed or being closed.
        if (!r.hasActiveMembership()) {
            throw new LendingForbiddenException("Membership of the reader is closed or being closed");
        }
        final Lending l = new Lending(b, r, lendingDurationInDays, fineValuePerDayInCents);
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
}
