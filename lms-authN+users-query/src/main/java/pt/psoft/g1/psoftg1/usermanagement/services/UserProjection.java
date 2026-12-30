package pt.psoft.g1.psoftg1.usermanagement.services;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pt.psoft.g1.psoftg1.usermanagement.api.UserViewAMQP;
import pt.psoft.g1.psoftg1.usermanagement.model.UserReadModel;
import pt.psoft.g1.psoftg1.usermanagement.repositories.UserReadRepository;

import java.util.Optional;

@Service
@RequiredArgsConstructor
@Transactional
public class UserProjection {

    private final UserReadRepository userReadRepo;

    /**
     * stores the state of a user, unless the read model already has a newer one (events may be repeated or arrive out
     * of order)
     */
    public void apply(final UserViewAMQP user) {
        final UserReadModel received = new UserReadModel(user.id(), user.username(), user.name(), user.enabled(),
                user.createdAt(), user.version(), user.changedAt(), user.changedBy());
        final Optional<UserReadModel> existing = userReadRepo.findById(user.id());
        if (existing.isPresent() && !received.isNewerThan(existing.get())) {
            return;
        }

        // same rule as lms-authN+users-command: if two accounts have the same username, the oldest one is kept
        for (final UserReadModel other : userReadRepo.findByUsernameAndIdNot(user.username(), user.id())) {
            if (!received.isOlderAccountThan(other)) {
                return;
            }
            userReadRepo.delete(other);
        }
        userReadRepo.save(received);
    }
}
