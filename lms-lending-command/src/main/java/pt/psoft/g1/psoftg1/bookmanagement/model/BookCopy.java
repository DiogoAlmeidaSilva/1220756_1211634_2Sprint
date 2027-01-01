package pt.psoft.g1.psoftg1.bookmanagement.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "book_copy")
public class BookCopy {

    @Id
    private UUID bookCopyId;

    @Column(nullable = false, updatable = false)
    private String isbn;

    protected BookCopy() {
    }

    public BookCopy(UUID bookCopyId, String isbn) {
        this.bookCopyId = Objects.requireNonNull(bookCopyId, "bookCopyId is required");
        this.isbn = Objects.requireNonNull(isbn, "isbn is required");
    }

    public UUID getBookCopyId() {
        return bookCopyId;
    }

    public String getIsbn() {
        return isbn;
    }
}
