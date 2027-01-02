package pt.psoft.g1.psoftg1.readermanagement.model;

import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.Embedded;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import pt.psoft.g1.psoftg1.replication.ChangeStamp;

/**
 * Local copy of the membership of a reader, which belongs to lms-reader.
 */
@Embeddable
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Membership {
    private static final String ACTIVE = "ACTIVE";

    @Column(name = "MEMBERSHIP_STATUS")
    private String status;

    @Column(name = "MEMBERSHIP_VERSION")
    private Long version;

    @Embedded
    @AttributeOverride(name = "modifiedAt", column = @Column(name = "MEMBERSHIP_MODIFIED_AT"))
    @AttributeOverride(name = "modifiedBy", column = @Column(name = "MEMBERSHIP_MODIFIED_BY"))
    private ChangeStamp changeStamp;

    public Membership(String status, Long version, ChangeStamp changeStamp) {
        if (status == null || version == null)
            throw new IllegalArgumentException("Missing status or version of the membership");
        this.status = status;
        this.version = version;
        this.changeStamp = changeStamp;
    }

    public boolean isActive() {
        return ACTIVE.equals(status);
    }

    public boolean isNewerThan(Membership other) {
        return other == null || ChangeStamp.isNewer(version, changeStamp, other.version, other.changeStamp);
    }
}
