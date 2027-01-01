package pt.psoft.g1.psoftg1.bookmanagement.infrastructure.repositories.impl;

import org.springframework.data.jpa.repository.JpaRepository;
import pt.psoft.g1.psoftg1.bookmanagement.model.BookCopy;
import pt.psoft.g1.psoftg1.bookmanagement.repositories.BookCopyRepository;

import java.util.UUID;

public interface SpringDataBookCopyRepository extends BookCopyRepository, JpaRepository<BookCopy, UUID> {
}
