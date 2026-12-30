package pt.psoft.g1.psoftg1.authormanagement.services;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import pt.psoft.g1.psoftg1.authormanagement.model.Author;
import pt.psoft.g1.psoftg1.authormanagement.repositories.AuthorRepository;
import pt.psoft.g1.psoftg1.bookmanagement.model.Book;
import pt.psoft.g1.psoftg1.bookmanagement.model.BookAuthor;
import pt.psoft.g1.psoftg1.bookmanagement.repositories.BookRepository;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AuthorService {
    private final AuthorRepository authorRepository;
    private final BookRepository bookRepository;

    public Optional<Author> findByAuthorNumber(Long authorNumber) {
        return authorRepository.findByAuthorNumber(authorNumber);
    }

    public List<Author> findByName(String name) {
        return authorRepository.findByNameStartingWith(name);
    }

    public List<Book> findBooksByAuthorNumber(Long authorNumber) {
        return bookRepository.findByAuthorNumber(authorNumber);
    }

    public List<Author> findCoAuthorsByAuthorNumber(Long authorNumber) {
        final Set<Long> coAuthors = findBooksByAuthorNumber(authorNumber).stream()
                .flatMap(book -> book.getAuthors().stream()).map(BookAuthor::getAuthorNumber)
                .filter(number -> !number.equals(authorNumber)).collect(Collectors.toSet());
        return authorRepository.findAll(coAuthors);
    }
}
