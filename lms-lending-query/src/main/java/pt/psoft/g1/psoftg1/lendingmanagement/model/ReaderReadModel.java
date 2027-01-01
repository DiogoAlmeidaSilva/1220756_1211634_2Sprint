package pt.psoft.g1.psoftg1.lendingmanagement.model;

import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import pt.psoft.g1.psoftg1.replication.ChangeStamp;

/**
 * CQRS - Read model. The reader data shown with the lendings. Only {@code LendingProjection} may change it.
 */
@Entity
@Table(name = "READER_READ")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // for ORM only
@AllArgsConstructor
public class ReaderReadModel {

    @Id
    @Column(name = "READER_NUMBER", length = 32)
    private String readerNumber;

    @Column(nullable = false)
    private String username;

    /** Version in lms-reader. It is null while the reader is only known through a lending. */
    private Long version;

    @Embedded
    private ChangeStamp changeStamp;

    public boolean isNewerThan(final ReaderReadModel other) {
        return ChangeStamp.isNewer(version, changeStamp, other.version, other.changeStamp);
    }
}
