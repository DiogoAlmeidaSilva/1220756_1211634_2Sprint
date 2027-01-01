package pt.psoft.g1.psoftg1.bookmanagement.services;

import pt.psoft.g1.psoftg1.bookmanagement.api.BookView;
import pt.psoft.g1.psoftg1.bookmanagement.model.Book;


/**
 *
 */
public interface BookService {

    Book create(CreateBookRequest request, String isbn);

    Book findByIsbn(String isbn);

    Book update(UpdateBookRequest request, Long currentVersion);

    Book removeBookPhoto(String isbn, long desiredVersion);

}
