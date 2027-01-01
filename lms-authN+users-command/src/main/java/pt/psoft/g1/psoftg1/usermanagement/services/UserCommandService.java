package pt.psoft.g1.psoftg1.usermanagement.services;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pt.psoft.g1.psoftg1.exceptions.ConflictException;
import pt.psoft.g1.psoftg1.replication.ReplicaIdentity;
import pt.psoft.g1.psoftg1.shared.repositories.ForbiddenNameRepository;
import pt.psoft.g1.psoftg1.usermanagement.model.Librarian;
import pt.psoft.g1.psoftg1.usermanagement.model.Reader;
import pt.psoft.g1.psoftg1.usermanagement.model.Role;
import pt.psoft.g1.psoftg1.usermanagement.model.User;
import pt.psoft.g1.psoftg1.usermanagement.publishers.UserEventsPublisher;
import pt.psoft.g1.psoftg1.usermanagement.repositories.UserRepository;

import java.util.List;

/**
 * CQRS - Command side. Validates the business rules, changes the write model and publishes an event, with which the query
 * side (lms-authN+users-query) updates its read model.
 */
@Service
@RequiredArgsConstructor
public class UserCommandService {

    private final UserRepository userRepo;
    private final EditUserMapper userEditMapper;
    private final ForbiddenNameRepository forbiddenNameRepository;
    private final UserEventsPublisher userEventsPublisher;
    private final ReplicaIdentity replica;

    @Transactional
    public User create(final CreateUserCommand command) {
        if (userRepo.findByUsername(command.username()).isPresent()) {
            throw new ConflictException("Username already exists!");
        }

        Iterable<String> words = List.of(command.name().split("\\s+"));
        for (String word : words) {
            if (!forbiddenNameRepository.findByForbiddenNameIsContained(word).isEmpty()) {
                throw new IllegalArgumentException("Name contains a forbidden word");
            }
        }

        final User user = newUser(command);
        user.setChangeStamp(replica.newChangeStamp());

        // flushed, so that the event has the new version
        final User saved = userRepo.saveAndFlush(user);
        userEventsPublisher.sendUserCreated(saved);
        return saved;
    }

    @Transactional
    public User update(final UpdateUserCommand command) {
        final User user = userRepo.getById(command.id());
        userEditMapper.update(command, user);
        user.setChangeStamp(replica.newChangeStamp());

        // flushed, so that the event has the new version
        final User saved = userRepo.saveAndFlush(user);
        userEventsPublisher.sendUserUpdated(saved);
        return saved;
    }

    @Transactional
    public User delete(final DeleteUserCommand command) {
        final User user = userRepo.getById(command.id());
        user.setEnabled(false);
        user.setChangeStamp(replica.newChangeStamp());

        // flushed, so that the event has the new version
        final User saved = userRepo.saveAndFlush(user);
        userEventsPublisher.sendUserDeleted(saved);
        return saved;
    }

    private User newUser(final CreateUserCommand command) {
        if (Role.READER.equals(command.role())) {
            return Reader.newReader(command.username(), command.password(), command.name());
        }
        if (Role.LIBRARIAN.equals(command.role())) {
            return Librarian.newLibrarian(command.username(), command.password(), command.name());
        }
        throw new IllegalArgumentException("Role must be " + Role.READER + " or " + Role.LIBRARIAN);
    }
}
