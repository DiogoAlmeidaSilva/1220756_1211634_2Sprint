package pt.psoft.g1.psoftg1.usermanagement.api;

import java.time.LocalDateTime;

/**
 * User received from lms-authN+users-command by AMQP. The other fields of the message, namely the password hash, are
 * deliberately ignored.
 */
public record UserViewAMQP(Long id, String username, String name, LocalDateTime createdAt, boolean enabled,
        Long version, Long changedAt, String changedBy) {
}
