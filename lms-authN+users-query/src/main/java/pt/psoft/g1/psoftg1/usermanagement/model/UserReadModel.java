package pt.psoft.g1.psoftg1.usermanagement.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.Comparator;

/**
 * CQRS - Read model. View of the User of the command side, with only what the queries need: no credentials nor business
 * rules. Only {@code UserProjection} may change it.
 */
@Entity
@Table(name = "T_USER_READ")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // for ORM only
@AllArgsConstructor
public class UserReadModel {

    // same id as in the command side, hence not generated
    @Id
    @Column(name = "USER_ID")
    private Long id;

    @Column(nullable = false)
    private String username;

    @Column(nullable = false)
    private String fullName;

    private boolean enabled;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    // version of the user in the command side, and when and in which of its instances it was made
    private Long version;

    private Long changedAt;

    private String changedBy;

    // same order as the ChangeStamp of lms-authN+users-command
    public boolean isNewerThan(final UserReadModel other) {
        return Comparator.comparing(UserReadModel::getVersion, Comparator.nullsFirst(Comparator.<Long> naturalOrder()))
                .thenComparing(UserReadModel::getChangedAt, Comparator.nullsFirst(Comparator.<Long> naturalOrder()))
                .thenComparing(UserReadModel::getChangedBy, Comparator.nullsFirst(Comparator.<String> naturalOrder()))
                .compare(this, other) > 0;
    }

    public boolean isOlderAccountThan(final UserReadModel other) {
        return Comparator.comparing(UserReadModel::getCreatedAt).thenComparing(UserReadModel::getId).compare(this,
                other) < 0;
    }
}
