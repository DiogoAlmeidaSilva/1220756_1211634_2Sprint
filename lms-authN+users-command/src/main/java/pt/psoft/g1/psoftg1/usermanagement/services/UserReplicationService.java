package pt.psoft.g1.psoftg1.usermanagement.services;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pt.psoft.g1.psoftg1.replication.ChangeStamp;
import pt.psoft.g1.psoftg1.usermanagement.api.UserViewAMQP;
import pt.psoft.g1.psoftg1.usermanagement.model.User;
import pt.psoft.g1.psoftg1.usermanagement.repositories.UserRepository;

import java.util.Optional;

@Service
@RequiredArgsConstructor
public class UserReplicationService {

    private final UserRepository userRepo;

    /**
     * stores the state of a user received from another replica, unless this one already has a newer state
     *
     * @return whether the received state was stored
     */
    @Transactional
    public boolean apply(final UserViewAMQP received) {
        final ChangeStamp stamp = new ChangeStamp(received.changedAt(), received.changedBy());
        final Optional<User> existing = userRepo.findById(received.id());
        if (existing.isPresent() && !ChangeStamp.isNewer(received.version(), stamp, existing.get().getVersion(),
                existing.get().getChangeStamp())) {
            return false;
        }

        // two replicas may have accepted the same username at the same time: every replica keeps the oldest account
        final Optional<User> sameUsername = userRepo.findByUsername(received.username())
                .filter(other -> !other.getId().equals(received.id()));
        if (sameUsername.isPresent()) {
            if (!isOlder(received, sameUsername.get())) {
                return false;
            }
            userRepo.delete(sameUsername.get());
            userRepo.flush();
        }

        final User user = existing.orElseGet(() -> User.newReplica(received.id(), received.type()));
        user.replicate(received.username(), received.passwordHash(), received.name(), received.authorities(),
                received.enabled(), stamp);
        userRepo.saveAndFlush(user);
        userRepo.overwriteVersion(received.id(), received.version(), received.createdAt());
        return true;
    }

    private static boolean isOlder(final UserViewAMQP received, final User other) {
        final int result = received.createdAt().compareTo(other.getCreatedAt());
        return result == 0 ? received.id() < other.getId() : result < 0;
    }
}
