package pt.psoft.g1.psoftg1.bookmanagement.repositories;

import pt.psoft.g1.psoftg1.bookmanagement.model.BookCopy;

import java.util.List;
import java.util.UUID;

public interface BookCopyRepository {
    boolean existsById(UUID bookCopyId);

    List<BookCopy> findAvailable(String isbn);

    BookCopy save(BookCopy copy);
}
