package pt.psoft.g1.psoftg1.readermanagement.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import pt.psoft.g1.psoftg1.replication.ChangeStamp;

/**
 * Local copy of the reader data a lending needs. The reader itself belongs to lms-reader.
 */
@Entity
@Table(name = "READER_DETAILS", uniqueConstraints = {
        @UniqueConstraint(name = "uc_reader_number", columnNames = { "READER_NUMBER" }) })
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ReaderDetails {
    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    @Getter(AccessLevel.NONE)
    private Long pk;

    @Version
    @Getter(AccessLevel.NONE)
    private Long lockVersion;

    @NotNull
    @Column(name = "READER_NUMBER", nullable = false)
    private String readerNumber;

    @NotNull
    @Column(nullable = false)
    private String username;

    /** Version in lms-reader. It is null while the reader is only known through a lending. */
    private Long sourceVersion;

    @Embedded
    private ChangeStamp changeStamp;

    /** Null while it is not known. */
    @Embedded
    private Membership membership;

    public ReaderDetails(String readerNumber, String username) {
        if (readerNumber == null || username == null)
            throw new IllegalArgumentException("A reader needs a reader number and a username");
        this.readerNumber = readerNumber;
        this.username = username;
    }

    public void replaceContent(String username, Long sourceVersion, ChangeStamp changeStamp) {
        if (username == null)
            throw new IllegalArgumentException("A reader needs a username");
        this.username = username;
        this.sourceVersion = sourceVersion;
        this.changeStamp = changeStamp;
    }

    public boolean replaceMembership(Membership newMembership) {
        if (!newMembership.isNewerThan(membership))
            return false;
        this.membership = newMembership;
        return true;
    }

    public boolean hasActiveMembership() {
        return membership == null || membership.isActive();
    }
}
