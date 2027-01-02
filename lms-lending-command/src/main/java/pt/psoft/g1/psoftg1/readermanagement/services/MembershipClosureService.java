package pt.psoft.g1.psoftg1.readermanagement.services;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pt.psoft.g1.psoftg1.lendingmanagement.repositories.LendingRepository;
import pt.psoft.g1.psoftg1.outbox.Outbox;
import pt.psoft.g1.psoftg1.readermanagement.api.MembershipClosureRequestAMQP;
import pt.psoft.g1.psoftg1.readermanagement.api.MembershipClosureResultAMQP;
import pt.psoft.g1.psoftg1.readermanagement.model.MembershipClosure;
import pt.psoft.g1.psoftg1.readermanagement.repositories.MembershipClosureRepository;
import pt.psoft.g1.psoftg1.replication.LendingReplicationService;
import pt.psoft.g1.psoftg1.shared.model.MembershipEvents;

/**
 * Verifies that a reader whose membership is being closed has no active lendings. The reader is blocked first and the
 * verification is made some time later (see MembershipClosureScheduler), so that it includes the lendings that other
 * replicas accepted before they knew about the closure.
 */
@Service
@RequiredArgsConstructor
public class MembershipClosureService {
    static final String ACTIVE_LENDINGS = "Reader has active lendings";

    private final LendingReplicationService replicationService;
    private final LendingRepository lendingRepository;
    private final MembershipClosureRepository closureRepository;
    private final Outbox outbox;

    @Transactional
    public void receive(MembershipClosureRequestAMQP request) {
        if (request.closureId() == null || request.readerNumber() == null || request.username() == null
                || request.membership() == null)
            throw new IllegalArgumentException("Incomplete request to close a membership");

        replicationService.applyMembership(request.readerNumber(), request.username(), request.membership());
        if (hasActiveLendings(request.readerNumber()))
            answer(request.closureId(), false);
        else
            closureRepository.save(new MembershipClosure(request.closureId(), request.readerNumber(),
                    System.currentTimeMillis()));
    }

    @Transactional
    public void decide(String closureId) {
        closureRepository.findById(closureId).ifPresent(closure -> {
            answer(closureId, !hasActiveLendings(closure.getReaderNumber()));
            closureRepository.delete(closure);
        });
    }

    private boolean hasActiveLendings(String readerNumber) {
        return !lendingRepository.listOutstandingByReaderNumber(readerNumber).isEmpty();
    }

    private void answer(String closureId, boolean approved) {
        outbox.add(approved ? MembershipEvents.CLOSURE_APPROVED : MembershipEvents.CLOSURE_REFUSED,
                new MembershipClosureResultAMQP(closureId, approved ? null : ACTIVE_LENDINGS));
    }
}
