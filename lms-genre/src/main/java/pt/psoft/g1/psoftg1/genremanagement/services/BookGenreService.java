package pt.psoft.g1.psoftg1.genremanagement.services;

import pt.psoft.g1.psoftg1.genremanagement.api.BookViewAMQP;

/**
 * Keeps the local projection of books per genre in sync with lms-books.
 */
public interface BookGenreService {

    void onBookCreated(BookViewAMQP book);

    void onBookUpdated(BookViewAMQP book);

    void onBookDeleted(BookViewAMQP book);
}
