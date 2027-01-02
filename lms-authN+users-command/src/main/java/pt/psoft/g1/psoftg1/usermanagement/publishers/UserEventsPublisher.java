package pt.psoft.g1.psoftg1.usermanagement.publishers;

import pt.psoft.g1.psoftg1.usermanagement.model.User;

/**
 * Tells the query side, and the other instances of the command side, about the changes made to the users.
 */
public interface UserEventsPublisher {

    void sendUserCreated(User user);

    void sendUserUpdated(User user);

    void sendUserDeleted(User user);

    void sendReaderAccountCreated(Long userId);

    void sendReaderAccountRejected(Long userId, String reason);

    void sendReaderAccountDisabled(String closureId);
}
