package pt.psoft.g1.psoftg1.usermanagement.api;

import pt.psoft.g1.psoftg1.replication.ChangeStamp;
import pt.psoft.g1.psoftg1.usermanagement.model.Librarian;
import pt.psoft.g1.psoftg1.usermanagement.model.Role;
import pt.psoft.g1.psoftg1.usermanagement.model.User;

import java.time.LocalDateTime;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Complete state of a user, so that any event is enough to create or to update it in another database.
 * The version, changedAt and changedBy tell which one of two states is the newest.
 */
public record UserViewAMQP(Long id, String username, String passwordHash, String name, String type,
        Set<String> authorities, LocalDateTime createdAt, boolean enabled, Long version, Long changedAt,
        String changedBy) {

    public static UserViewAMQP from(final User user) {
        final ChangeStamp stamp = user.getChangeStamp();
        return new UserViewAMQP(user.getId(), user.getUsername(), user.getPassword(), user.getName().toString(),
                user instanceof Librarian ? Role.LIBRARIAN : Role.READER,
                user.getAuthorities().stream().map(Role::getAuthority).collect(Collectors.toSet()),
                user.getCreatedAt(), user.isEnabled(), user.getVersion(),
                stamp == null ? null : stamp.getModifiedAt(), stamp == null ? null : stamp.getModifiedBy());
    }
}
