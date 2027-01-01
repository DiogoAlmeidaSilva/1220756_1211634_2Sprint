package pt.psoft.g1.psoftg1.readermanagement.model;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.io.Serializable;
import java.time.LocalDate;


@Embeddable
public class ReaderNumber implements Serializable {
    @Column(name = "READER_NUMBER", unique = true)
    private String readerNumber;

    public ReaderNumber(int year, long number) {
        this.readerNumber = year + "/" + number;
    }

    public ReaderNumber(long number) {
        this.readerNumber = LocalDate.now().getYear() + "/" + number;
    }

    public ReaderNumber(String readerNumber) {
        if (readerNumber == null || !readerNumber.matches("\\d{4}/\\d+"))
            throw new IllegalArgumentException("Invalid reader number: " + readerNumber);
        this.readerNumber = readerNumber;
    }

    public static ReaderNumber generate() {
        return new ReaderNumber(ReaderNumberGenerator.generate());
    }

    protected ReaderNumber() {}

    public String toString() {
        return this.readerNumber;
    }
}
