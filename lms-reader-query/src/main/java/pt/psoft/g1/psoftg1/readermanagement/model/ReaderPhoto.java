package pt.psoft.g1.psoftg1.readermanagement.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Kept apart from the reader so that the lists do not load the images.
 */
@Entity
@Table(name = "READER_PHOTO")
@Getter
@AllArgsConstructor
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ReaderPhoto {
    private static final int CONTENT_MAX_LENGTH = 1_000_000;

    @Id
    @Column(name = "READER_NUMBER", length = 30)
    private String readerNumber;

    @Column(length = CONTENT_MAX_LENGTH)
    private byte[] content;
}
