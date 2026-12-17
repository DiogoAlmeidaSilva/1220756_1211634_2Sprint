package pt.psoft.g1.psoftg1.genremanagement.model;

import jakarta.persistence.*;
import lombok.Getter;

/**
 * Local read model (projection) of the books owned by lms-books.
 * Only the data needed by this microservice is kept: the book ISBN and its genre.
 * It is fed by the BOOK_CREATED / BOOK_UPDATED / BOOK_DELETED events.
 */
@Entity
@Table(name = "book_genre")
public class BookGenre {

    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    long pk;

    @Getter
    @Column(unique = true, nullable = false, length = 16)
    String isbn;

    @Getter
    @Column(nullable = false, length = Genre.GENRE_MAX_LENGTH)
    String genre;

    protected BookGenre() {
    }

    public BookGenre(String isbn, String genre) {
        if (isbn == null || isbn.isBlank())
            throw new IllegalArgumentException("Isbn cannot be blank");
        this.isbn = isbn;
        setGenre(genre);
    }

    public void setGenre(String genre) {
        if (genre == null || genre.isBlank())
            throw new IllegalArgumentException("Genre cannot be blank");
        this.genre = genre;
    }
}
