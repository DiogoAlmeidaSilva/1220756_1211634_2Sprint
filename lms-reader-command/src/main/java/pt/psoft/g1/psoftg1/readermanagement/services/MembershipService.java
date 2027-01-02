package pt.psoft.g1.psoftg1.readermanagement.services;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pt.psoft.g1.psoftg1.exceptions.NotFoundException;
import pt.psoft.g1.psoftg1.readermanagement.model.MembershipStatus;
import pt.psoft.g1.psoftg1.readermanagement.model.ReaderDetails;
import pt.psoft.g1.psoftg1.readermanagement.publishers.ReaderEventsPublisher;
import pt.psoft.g1.psoftg1.readermanagement.repositories.ReaderRepository;
import pt.psoft.g1.psoftg1.replication.ReplicaIdentity;

import java.util.UUID;

/**
 * Closes the membership of a reader (saga). New lendings are blocked as soon as it starts. If lms-lending-command finds
 * active lendings, the membership becomes active again. Otherwise lms-authN+users-command disables the account and only
 * then the membership is closed. The reader is never deleted, so the history of its lendings is kept.
 */
@Service
@RequiredArgsConstructor
public class MembershipService {
    private final ReaderRepository readerRepository;
    private final ReaderEventsPublisher readerEventsPublisher;
    private final ReplicaIdentity replica;

    @Transactional
    public ReaderDetails requestClosure(String readerNumber) {
        final ReaderDetails reader = readerRepository.findByReaderNumber(readerNumber)
                .orElseThrow(() -> new NotFoundException("Cannot find reader"));
        reader.startClosure(UUID.randomUUID().toString(), replica.getId());
        final ReaderDetails saved = publish(reader);
        readerEventsPublisher.sendClosureRequested(saved);
        return saved;
    }

    @Transactional
    public void approveClosure(String closureId) {
        readerRepository.findByPendingClosureId(closureId).ifPresent(reader -> {
            if (isClosing(reader))
                readerEventsPublisher.sendAccountDisableRequested(reader);
            else
                reader.forgetClosure();
        });
    }

    @Transactional
    public void refuseClosure(String closureId, String reason) {
        readerRepository.findByPendingClosureId(closureId).ifPresent(reader -> {
            if (isClosing(reader)) {
                reader.refuseClosure(reason, replica.getId());
                publish(reader);
            } else
                reader.forgetClosure();
        });
    }

    /** The account is already disabled. */
    @Transactional
    public void completeClosure(String closureId) {
        readerRepository.findByPendingClosureId(closureId).ifPresent(reader -> {
            reader.completeClosure(replica.getId());
            publish(reader);
        });
    }

    private static boolean isClosing(ReaderDetails reader) {
        return reader.getMembership().getStatus() == MembershipStatus.CLOSING;
    }

    private ReaderDetails publish(ReaderDetails reader) {
        final ReaderDetails saved = readerRepository.save(reader);
        readerEventsPublisher.sendReaderUpdated(saved);
        return saved;
    }
}
