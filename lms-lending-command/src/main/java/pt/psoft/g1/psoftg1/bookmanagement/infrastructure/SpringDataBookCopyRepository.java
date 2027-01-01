package pt.psoft.g1.psoftg1.bookmanagement.infrastructure;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.CrudRepository;
import org.springframework.data.repository.query.Param;
import pt.psoft.g1.psoftg1.bookmanagement.model.BookCopy;
import pt.psoft.g1.psoftg1.bookmanagement.repositories.BookCopyRepository;

import java.util.List;
import java.util.UUID;

public interface SpringDataBookCopyRepository extends BookCopyRepository, CrudRepository<BookCopy, UUID> {
    @Override
    @Query("SELECT c FROM BookCopy c WHERE c.isbn = :isbn AND NOT EXISTS (" +
            "SELECT l FROM Lending l WHERE l.bookCopyId = c.bookCopyId " +
            "AND l.status <> pt.psoft.g1.psoftg1.lendingmanagement.model.LendingStatus.RETURNED)")
    List<BookCopy> findAvailable(@Param("isbn") String isbn);
}
