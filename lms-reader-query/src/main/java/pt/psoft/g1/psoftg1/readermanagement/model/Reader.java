package pt.psoft.g1.psoftg1.readermanagement.model;

import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import pt.psoft.g1.psoftg1.replication.ChangeStamp;

import java.time.LocalDate;
import java.util.List;

@Entity
@Table(name = "READER", indexes = { @Index(name = "IDX_READER_USERNAME", columnList = "USERNAME"),
        @Index(name = "IDX_READER_PHONE_NUMBER", columnList = "PHONE_NUMBER") })
@Getter
@Builder(toBuilder = true)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Reader {
    private static final int INTERESTS_MAX_LENGTH = 1_000_000;

    @Id
    @Column(name = "READER_NUMBER", length = 30)
    private String readerNumber;

    @Column(name = "USERNAME", nullable = false)
    private String username;

    @Column(nullable = false, length = 150)
    private String fullName;

    // The command never changes the date of an existing reader
    @Column(nullable = false, updatable = false)
    private LocalDate birthDate;

    @Column(name = "PHONE_NUMBER", nullable = false)
    private String phoneNumber;

    private boolean gdprConsent;
    private boolean marketingConsent;
    private boolean thirdPartySharingConsent;

    @Convert(converter = InterestListConverter.class)
    @Column(nullable = false, length = INTERESTS_MAX_LENGTH)
    private List<String> interestList;

    private String photoFile;

    @Embedded
    @AttributeOverride(name = "version", column = @Column(name = "CONTENT_VERSION"))
    @AttributeOverride(name = "modifiedAt", column = @Column(name = "MODIFIED_AT"))
    @AttributeOverride(name = "modifiedBy", column = @Column(name = "MODIFIED_BY"))
    private ChangeStamp contentStamp;

    @Embedded
    @AttributeOverride(name = "version", column = @Column(name = "PHOTO_VERSION"))
    @AttributeOverride(name = "modifiedAt", column = @Column(name = "PHOTO_MODIFIED_AT"))
    @AttributeOverride(name = "modifiedBy", column = @Column(name = "PHOTO_MODIFIED_BY"))
    private ChangeStamp photoStamp;

    /** Null if it is not known, which is the same as active. */
    private String membershipStatus;

    /** Why the last request to close the membership was refused, or null. */
    private String closureRefusal;

    // it changes independently of the other data
    @Embedded
    @AttributeOverride(name = "version", column = @Column(name = "MEMBERSHIP_VERSION"))
    @AttributeOverride(name = "modifiedAt", column = @Column(name = "MEMBERSHIP_MODIFIED_AT"))
    @AttributeOverride(name = "modifiedBy", column = @Column(name = "MEMBERSHIP_MODIFIED_BY"))
    private ChangeStamp membershipStamp;

    /** Has the version of the membership, if it ever changed, because it is not part of the version of the reader. */
    public String getETag() {
        return membershipStamp == null || membershipStamp.getVersion() == 0 ? Long.toString(getVersion())
                : getVersion() + "." + membershipStamp.getVersion();
    }

    public String getMembershipStatus() {
        return membershipStatus == null ? "ACTIVE" : membershipStatus;
    }

    public Long getVersion() {
        return contentStamp.getVersion() + photoStamp.getVersion();
    }
}
