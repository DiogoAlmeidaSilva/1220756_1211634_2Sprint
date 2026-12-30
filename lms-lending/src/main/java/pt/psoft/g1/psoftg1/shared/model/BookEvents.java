package pt.psoft.g1.psoftg1.shared.model;

/**
 * Events published by lms-books.
 */
public interface BookEvents {
    String EXCHANGE = "LMS.books";
    String SEED_QUEUE = "LMS.books.seed";

    String BOOK_CREATED = "BOOK_CREATED";
    String BOOK_UPDATED = "BOOK_UPDATED";
}
