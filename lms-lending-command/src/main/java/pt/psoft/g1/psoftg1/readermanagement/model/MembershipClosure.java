package pt.psoft.g1.psoftg1.readermanagement.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Request to close a membership that this replica still has to answer.
 */
@Entity
@Table(name = "MEMBERSHIP_CLOSURE")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MembershipClosure {
    @Id
    @Column(length = 36)
    private String closureId;

    @Column(nullable = false)
    private String readerNumber;

    @Column(nullable = false)
    private long receivedAt;

    public MembershipClosure(String closureId, String readerNumber, long receivedAt) {
        this.closureId = closureId;
        this.readerNumber = readerNumber;
        this.receivedAt = receivedAt;
    }
}
