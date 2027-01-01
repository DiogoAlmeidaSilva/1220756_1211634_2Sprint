package pt.psoft.g1.psoftg1.bookmanagement.repositories;

import pt.psoft.g1.psoftg1.bookmanagement.model.BookCopy;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface BookCopyRepository {
    Optional<BookCopy> findById(UUID bookCopyId);

    List<BookCopy> findByIsbn(String isbn);

    BookCopy save(BookCopy copy);
}
