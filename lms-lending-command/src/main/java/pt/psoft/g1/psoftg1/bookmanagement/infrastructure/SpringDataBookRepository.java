package pt.psoft.g1.psoftg1.bookmanagement.infrastructure;

import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.CrudRepository;
import org.springframework.data.repository.query.Param;
import pt.psoft.g1.psoftg1.bookmanagement.model.Book;
import pt.psoft.g1.psoftg1.bookmanagement.repositories.BookRepository;

import jakarta.persistence.LockModeType;

import java.util.Optional;

public interface SpringDataBookRepository extends BookRepository, CrudRepository<Book, Long> {
    @Override
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT b FROM Book b WHERE b.isbn = :isbn")
    Optional<Book> findAndLockByIsbn(@Param("isbn") String isbn);
}
