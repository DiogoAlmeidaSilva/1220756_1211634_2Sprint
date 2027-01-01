package pt.psoft.g1.psoftg1.shared.model;

/**
 * lms-books-command decides the merges. Each service that stores genres then changes its own data. lms-books-command and
 * lms-reader-command both have this contract, so a change must be made in the two.
 */
public interface GenreEvents {
    /**
     * In the exchange of the books: a librarian merged two genres. In the exchange of the readers: a replica of
     * lms-reader-command already changed the readers, and the others must do the same with any it did not know.
     */
    String GENRE_MERGED = "GENRE_MERGED";

    /** Merges for lms-reader-command. It is shared by its replicas, so that only one changes each reader. */
    String READERS_QUEUE = "LMS.readers.genre-merges";
    String READERS_DEAD_LETTER_QUEUE = "LMS.readers.dlq";
}
