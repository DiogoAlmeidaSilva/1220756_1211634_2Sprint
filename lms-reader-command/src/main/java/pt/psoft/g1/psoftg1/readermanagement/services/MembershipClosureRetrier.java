package pt.psoft.g1.psoftg1.readermanagement.services;

import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * Keeps a closure from waiting forever for an answer, for example because its request went to a dead letter queue.
 */
@Profile("!test")
@Component
@RequiredArgsConstructor
public class MembershipClosureRetrier {
    private static final Logger LOGGER = LoggerFactory.getLogger(MembershipClosureRetrier.class);

    private final MembershipService membershipService;

    @Value("${lms.membership.resend-after:60s}")
    private Duration resendAfter;

    @Scheduled(fixedDelayString = "${lms.membership.check-ms:10000}")
    public void resend() {
        try {
            membershipService.resendRequestsSentBefore(System.currentTimeMillis() - resendAfter.toMillis());
        } catch (RuntimeException e) {
            LOGGER.error("Could not resend the requests to close memberships, will try again: {}", e.getMessage());
        }
    }
}
