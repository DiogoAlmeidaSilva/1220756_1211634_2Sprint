package pt.psoft.g1.psoftg1.shared.model;

/**
 * Events published by the lms-books microservice (exchange "LMS.books").
 * lms-genre consumes them to keep a local read model of the books per genre.
 */
public interface BookEvents {
    String EXCHANGE = "LMS.books";

    String BOOK_CREATED = "BOOK_CREATED";
    String BOOK_UPDATED = "BOOK_UPDATED";
    String BOOK_DELETED = "BOOK_DELETED";
}
