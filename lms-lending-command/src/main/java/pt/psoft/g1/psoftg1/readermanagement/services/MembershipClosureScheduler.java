package pt.psoft.g1.psoftg1.readermanagement.services;

import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import pt.psoft.g1.psoftg1.readermanagement.model.MembershipClosure;
import pt.psoft.g1.psoftg1.readermanagement.repositories.MembershipClosureRepository;
import pt.psoft.g1.psoftg1.replication.seed.QueueBarrier;

import java.util.List;

@Profile("!test")
@Component
@RequiredArgsConstructor
public class MembershipClosureScheduler {
    private static final Logger LOGGER = LoggerFactory.getLogger(MembershipClosureScheduler.class);

    private final MembershipClosureRepository closureRepository;
    private final MembershipClosureService closureService;
    private final QueueBarrier barrier;

    /** Must be longer than the time an event takes to reach the other replicas. */
    @Value("${lms.membership.verification-delay-ms:5000}")
    private long verificationDelayMs;

    @Scheduled(fixedDelayString = "${lms.membership.check-ms:1000}")
    public void decidePending() {
        try {
            final List<MembershipClosure> closures = closureRepository
                    .findByReceivedAtLessThanEqualOrderByReceivedAt(System.currentTimeMillis() - verificationDelayMs);
            if (closures.isEmpty())
                return;
            // the lendings already received from the other replicas are stored first
            barrier.await();
            closures.forEach(closure -> closureService.decide(closure.getClosureId()));
        } catch (RuntimeException e) {
            LOGGER.error("Could not verify the memberships being closed, will try again: {}", e.getMessage());
        }
    }
}
