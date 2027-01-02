package pt.psoft.g1.psoftg1.usermanagement.infrastructure;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import pt.psoft.g1.psoftg1.outbox.Outbox;
import pt.psoft.g1.psoftg1.shared.model.ReaderAccountEvents;
import pt.psoft.g1.psoftg1.shared.model.UserEvents;
import pt.psoft.g1.psoftg1.usermanagement.api.ReaderAccountDisabledAMQP;
import pt.psoft.g1.psoftg1.usermanagement.api.ReaderAccountResultAMQP;
import pt.psoft.g1.psoftg1.usermanagement.api.UserViewAMQP;
import pt.psoft.g1.psoftg1.usermanagement.model.User;
import pt.psoft.g1.psoftg1.usermanagement.publishers.UserEventsPublisher;

/**
 * The events are not sent directly to the broker, but stored in the outbox in the transaction of the command
 */
@Service
@RequiredArgsConstructor
public class UserEventsPublisherImpl implements UserEventsPublisher {

    private final Outbox outbox;

    @Override
    public void sendUserCreated(final User user) {
        outbox.add(UserEvents.USER_CREATED, UserViewAMQP.from(user));
    }

    @Override
    public void sendUserUpdated(final User user) {
        outbox.add(UserEvents.USER_UPDATED, UserViewAMQP.from(user));
    }

    @Override
    public void sendUserDeleted(final User user) {
        outbox.add(UserEvents.USER_DELETED, UserViewAMQP.from(user));
    }

    @Override
    public void sendReaderAccountCreated(final Long userId) {
        outbox.add(ReaderAccountEvents.ACCOUNT_CREATED, new ReaderAccountResultAMQP(userId, null));
    }

    @Override
    public void sendReaderAccountRejected(final Long userId, final String reason) {
        outbox.add(ReaderAccountEvents.ACCOUNT_REJECTED, new ReaderAccountResultAMQP(userId, reason));
    }

    @Override
    public void sendReaderAccountDisabled(final String closureId) {
        outbox.add(ReaderAccountEvents.ACCOUNT_DISABLED, new ReaderAccountDisabledAMQP(closureId));
    }
}
