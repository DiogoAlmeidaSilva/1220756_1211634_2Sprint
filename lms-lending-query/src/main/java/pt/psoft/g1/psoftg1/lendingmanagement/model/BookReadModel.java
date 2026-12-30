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
 * CQRS - Read model. The book data shown with the lendings. Only {@code LendingProjection} may change it.
 */
@Entity
@Table(name = "BOOK_READ")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // for ORM only
@AllArgsConstructor
public class BookReadModel {

    @Id
    @Column(name = "ISBN", length = 16)
    private String isbn;

    @Column(nullable = false)
    private String title;

    /** Version in lms-books. It is null while the book is only known through a lending. */
    private Long version;

    @Embedded
    private ChangeStamp changeStamp;

    public boolean isNewerThan(final BookReadModel other) {
        return ChangeStamp.isNewer(version, changeStamp, other.version, other.changeStamp);
    }
}
