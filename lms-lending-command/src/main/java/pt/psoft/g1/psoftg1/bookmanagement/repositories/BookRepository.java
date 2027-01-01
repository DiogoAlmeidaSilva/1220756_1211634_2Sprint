package pt.psoft.g1.psoftg1.bookmanagement.repositories;

import pt.psoft.g1.psoftg1.bookmanagement.model.Book;

import java.util.Optional;

public interface BookRepository {

    Optional<Book> findByIsbn(String isbn);

    Optional<Book> findAndLockByIsbn(String isbn);

    Book save(Book book);
}
