package pt.psoft.g1.psoftg1.readermanagement.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "reader_block")
public class ReaderBlock {

    @Id
    @Column(length = 32)
    private String lendingNumber;

    @Column(nullable = false, updatable = false)
    private String readerNumber;

    @Column(nullable = false, updatable = false)
    private UUID bookCopyId;

    @Column(nullable = false, updatable = false)
    private LocalDate blockedAt;

    protected ReaderBlock() {
    }

    public ReaderBlock(String lendingNumber, String readerNumber, UUID bookCopyId, LocalDate blockedAt) {
        this.lendingNumber = Objects.requireNonNull(lendingNumber, "lendingNumber is required");
        this.readerNumber = Objects.requireNonNull(readerNumber, "readerNumber is required");
        this.bookCopyId = Objects.requireNonNull(bookCopyId, "bookCopyId is required");
        this.blockedAt = Objects.requireNonNull(blockedAt, "blockedAt is required");
    }

    public String getLendingNumber() {
        return lendingNumber;
    }

    public String getReaderNumber() {
        return readerNumber;
    }

    public UUID getBookCopyId() {
        return bookCopyId;
    }

    public LocalDate getBlockedAt() {
        return blockedAt;
    }
}
