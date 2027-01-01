package pt.psoft.g1.psoftg1.genremanagement.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.Size;
import lombok.Getter;

@Entity
@Table
public class Genre {
    @Transient
    private final int GENRE_MAX_LENGTH = 100;
    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    long pk;

    @Size(min = 1, max = GENRE_MAX_LENGTH, message = "Genre name must be between 1 and 100 characters")
    @Column(unique = true, nullable = false, length = GENRE_MAX_LENGTH)
    @Getter
    String genre;

    /**
     * Name of the genre that replaced this one, or null while this one is in use. A merged genre is kept, so that late
     * events and the bootstrap do not create it again.
     */
    @Column(length = GENRE_MAX_LENGTH)
    @Getter
    private String mergedInto;

    @Getter
    private Long mergedAt;

    @Getter
    private String mergedBy;

    protected Genre() {
    }

    public Genre(String genre) {
        setGenre(genre);
    }

    private void setGenre(String genre) {
        if (genre == null)
            throw new IllegalArgumentException("Genre cannot be null");
        if (genre.isBlank())
            throw new IllegalArgumentException("Genre cannot be blank");
        if (genre.length() > GENRE_MAX_LENGTH)
            throw new IllegalArgumentException("Genre has a maximum of 4096 characters");
        this.genre = genre;
    }

    public boolean isMerged() {
        return mergedInto != null;
    }

    public void mergeInto(String target, Long mergedAt, String mergedBy) {
        this.mergedInto = target;
        this.mergedAt = mergedAt;
        this.mergedBy = mergedBy;
    }

    public void undoMerge() {
        mergeInto(null, null, null);
    }

    public String toString() {
        return genre;
    }
}
