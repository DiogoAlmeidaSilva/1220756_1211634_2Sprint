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
        sendPendingRequest(saved);
        return saved;
    }

    @Transactional
    public void approveClosure(String closureId) {
        readerRepository.findByPendingClosureId(closureId).ifPresent(reader -> {
            if (reader.getMembership().getStatus() == MembershipStatus.CLOSING) {
                reader.approveClosure(replica.getId());
                sendPendingRequest(publish(reader));
            } else
                forgetIfDecided(reader);
        });
    }

    @Transactional
    public void refuseClosure(String closureId, String reason) {
        readerRepository.findByPendingClosureId(closureId).ifPresent(reader -> {
            if (reader.getMembership().getStatus() == MembershipStatus.CLOSING) {
                reader.refuseClosure(reason, replica.getId());
                publish(reader);
            } else
                forgetIfDecided(reader);
        });
    }

    /** The account is already disabled. */
    @Transactional
    public void completeClosure(String closureId) {
        readerRepository.findByPendingClosureId(closureId).ifPresent(reader -> {
            if (reader.getMembership().getStatus() == MembershipStatus.CLOSED)
                reader.forgetClosure();
            else {
                reader.completeClosure(replica.getId());
                publish(reader);
            }
        });
    }

    /**
     * Sends again the requests that were not answered. The services can answer the same request more than once.
     */
    @Transactional
    public void resendRequestsSentBefore(long limit) {
        readerRepository.findByClosureSentAtLessThanEqual(limit).forEach(this::sendPendingRequest);
    }

    private void sendPendingRequest(ReaderDetails reader) {
        switch (reader.getMembership().getStatus()) {
            case CLOSING -> {
                reader.closureSent();
                readerEventsPublisher.sendClosureRequested(reader);
            }
            case DISABLING_ACCOUNT -> {
                reader.closureSent();
                readerEventsPublisher.sendAccountDisableRequested(reader);
            }
            default -> reader.forgetClosure();
        }
    }

    /** Another replica can have decided another request. A repeated answer does not stop the account from being disabled. */
    private static void forgetIfDecided(ReaderDetails reader) {
        if (reader.getMembership().getStatus() != MembershipStatus.DISABLING_ACCOUNT)
            reader.forgetClosure();
    }

    private ReaderDetails publish(ReaderDetails reader) {
        final ReaderDetails saved = readerRepository.save(reader);
        readerEventsPublisher.sendReaderUpdated(saved);
        return saved;
    }
}
