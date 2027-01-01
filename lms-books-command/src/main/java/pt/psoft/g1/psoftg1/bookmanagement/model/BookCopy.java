package pt.psoft.g1.psoftg1.bookmanagement.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "book_copy")
public class BookCopy {

    @Id
    private UUID bookCopyId;

    @Column(nullable = false, updatable = false)
    private String isbn;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private BookCopyStatus status;

    @Version
    private Long version;

    protected BookCopy() {
        // exigido pelo JPA
    }

    public BookCopy(String isbn) {
        this(UUID.randomUUID(), isbn);
    }

    public BookCopy(UUID bookCopyId, String isbn) {
        this.bookCopyId = Objects.requireNonNull(bookCopyId, "bookCopyId is required");
        this.isbn = Objects.requireNonNull(isbn, "isbn is required");
        this.status = BookCopyStatus.IN_INVENTORY;
    }

    public void markAsLost() {
        this.status = BookCopyStatus.LOST;
    }

    public UUID getBookCopyId() {
        return bookCopyId;
    }

    public String getIsbn() {
        return isbn;
    }

    public BookCopyStatus getStatus() {
        return status;
    }
}
