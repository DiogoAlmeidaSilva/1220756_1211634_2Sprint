package pt.psoft.g1.psoftg1.bookmanagement.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import pt.psoft.g1.psoftg1.replication.ChangeStamp;

/**
 * Local copy of the book data a lending needs. The book itself belongs to lms-books.
 */
@Entity
@Table(name = "Book", uniqueConstraints = { @UniqueConstraint(name = "uc_book_isbn", columnNames = { "ISBN" }) })
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Book {
    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    @Getter(AccessLevel.NONE)
    private Long pk;

    @Version
    @Getter(AccessLevel.NONE)
    private Long lockVersion;

    @NotNull
    @Column(name = "ISBN", nullable = false, length = 16)
    private String isbn;

    @NotNull
    @Column(nullable = false)
    private String title;

    /** Version in lms-books. It is null while the book is only known through a lending. */
    private Long sourceVersion;

    @Embedded
    private ChangeStamp changeStamp;

    public Book(String isbn, String title) {
        if (isbn == null || title == null)
            throw new IllegalArgumentException("A book needs an ISBN and a title");
        this.isbn = isbn;
        this.title = title;
    }

    public void replaceContent(String title, Long sourceVersion, ChangeStamp changeStamp) {
        if (title == null)
            throw new IllegalArgumentException("A book needs a title");
        this.title = title;
        this.sourceVersion = sourceVersion;
        this.changeStamp = changeStamp;
    }
}
