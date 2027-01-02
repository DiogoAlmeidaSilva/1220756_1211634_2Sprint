package pt.psoft.g1.psoftg1.readermanagement.model;

import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.Embedded;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import pt.psoft.g1.psoftg1.replication.ChangeStamp;

/**
 * It has its own stamp, so that a change that the reader makes at the same time in another replica does not undo the
 * closure.
 */
@Embeddable
@Getter
@AllArgsConstructor
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Membership {
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR) // MySQL would create an ENUM column, which is not updated with new statuses
    @Column(name = "MEMBERSHIP_STATUS")
    private MembershipStatus status;

    /** Why the last request to close it was refused, or null. */
    private String closureRefusal;

    @Embedded
    @AttributeOverride(name = "version", column = @Column(name = "MEMBERSHIP_VERSION"))
    @AttributeOverride(name = "modifiedAt", column = @Column(name = "MEMBERSHIP_MODIFIED_AT"))
    @AttributeOverride(name = "modifiedBy", column = @Column(name = "MEMBERSHIP_MODIFIED_BY"))
    private ChangeStamp stamp;

    public static Membership initial() {
        return new Membership(MembershipStatus.ACTIVE, null, ChangeStamp.initial());
    }

    public Membership changedTo(MembershipStatus newStatus, String refusal, String changedBy) {
        return new Membership(newStatus, refusal, stamp.changedBy(changedBy));
    }
}
