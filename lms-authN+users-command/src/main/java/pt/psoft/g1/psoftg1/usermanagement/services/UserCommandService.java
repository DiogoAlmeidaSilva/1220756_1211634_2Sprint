package pt.psoft.g1.psoftg1.usermanagement.services;

import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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

import java.util.Optional;

/**
 * CQRS - Command side. Validates the business rules, changes the write model and publishes an event, with which the query
 * side (lms-authN+users-query) updates its read model.
 */
@Service
@RequiredArgsConstructor
public class UserCommandService {
    private static final Logger LOGGER = LoggerFactory.getLogger(UserCommandService.class);


    private final UserRepository userRepo;
    private final EditUserMapper userEditMapper;
    private final ForbiddenNameRepository forbiddenNameRepository;
    private final UserEventsPublisher userEventsPublisher;
    private final ReplicaIdentity replica;

    @Transactional
    public User create(final CreateUserCommand command) {
        validateNewUser(command.username(), command.name());

        final User user = newUser(command);
        user.setChangeStamp(replica.newChangeStamp());

        // flushed, so that the event has the new version
        final User saved = userRepo.saveAndFlush(user);
        userEventsPublisher.sendUserCreated(saved);
        return saved;
    }

    /**
     * creates the account of a reader registered in lms-reader-command and answers that it was created. A request that
     * was already handled is only answered again
     */
    @Transactional
    public void createReaderAccount(final CreateReaderAccountCommand command) {
        if (userRepo.findById(command.userId()).isEmpty()) {
            validateNewUser(command.username(), command.name());
            final User saved = userRepo.saveAndFlush(Reader.newRegisteredReader(command.userId(), command.username(),
                    command.passwordHash(), command.name(), replica.newChangeStamp()));
            userEventsPublisher.sendUserCreated(saved);
        }
        userEventsPublisher.sendReaderAccountCreated(command.userId());
    }

    @Transactional
    public void rejectReaderAccount(final Long userId, final String reason) {
        userEventsPublisher.sendReaderAccountRejected(userId, reason);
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
        return disable(userRepo.getById(command.id()));
    }

    /**
     * disables the account of a reader whose membership is being closed in lms-reader-command and answers. A request that
     * was already handled is only answered again.
     * <p>
     * An account with a known id exists, so if it is not found it did not arrive from another replica yet. Nothing is
     * answered and lms-reader-command asks again. Without the id, the reader was not registered with an account and may
     * not have one, so there is nothing to disable
     */
    @Transactional
    public void disableReaderAccount(final DisableReaderAccountCommand command) {
        final Optional<User> account = command.accountId() == null ? userRepo.findByUsername(command.username())
                : userRepo.findById(command.accountId());
        if (account.isEmpty() && command.accountId() != null) {
            LOGGER.warn("The account of the closure {} is not known yet", command.closureId());
            return;
        }

        final Optional<User> reader = account.filter(UserCommandService::isReader);
        if (reader.isEmpty()) {
            LOGGER.warn("The reader of the closure {} has no account to disable", command.closureId());
        }
        reader.filter(User::isEnabled).ifPresent(this::disable);
        userEventsPublisher.sendReaderAccountDisabled(command.closureId());
    }

    private static boolean isReader(final User user) {
        return user.getAuthorities().contains(new Role(Role.READER));
    }

    private User disable(final User user) {
        user.setEnabled(false);
        user.setChangeStamp(replica.newChangeStamp());

        // flushed, so that the event has the new version
        final User saved = userRepo.saveAndFlush(user);
        userEventsPublisher.sendUserDeleted(saved);
        return saved;
    }

    private void validateNewUser(final String username, final String name) {
        if (userRepo.findByUsername(username).isPresent()) {
            throw new ConflictException("Username already exists!");
        }

        for (final String word : name.split("\\s+")) {
            if (!forbiddenNameRepository.findByForbiddenNameIsContained(word).isEmpty()) {
                throw new IllegalArgumentException("Name contains a forbidden word");
            }
        }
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
