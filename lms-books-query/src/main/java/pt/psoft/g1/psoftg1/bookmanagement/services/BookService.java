package pt.psoft.g1.psoftg1.bookmanagement.services;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import pt.psoft.g1.psoftg1.bookmanagement.model.Book;
import pt.psoft.g1.psoftg1.bookmanagement.repositories.BookRepository;
import pt.psoft.g1.psoftg1.exceptions.NotFoundException;
import pt.psoft.g1.psoftg1.shared.services.Page;

import java.util.Comparator;
import java.util.List;

@Service
@RequiredArgsConstructor
public class BookService {
    private final BookRepository bookRepository;

    public Book findByIsbn(String isbn) {
        return bookRepository.findByIsbn(isbn).orElseThrow(() -> new NotFoundException(Book.class, isbn));
    }

    public List<Book> findBooks(String title, String genre, String authorName) {
        final List<Book> books = bookRepository.findByTitleOrGenreOrAuthorName(title, genre, authorName).stream()
                .sorted(Comparator.comparing(Book::getTitle)).toList();
        if (books.isEmpty())
            throw new NotFoundException("No books found with the provided criteria");
        return books;
    }

    public List<Book> searchBooks(Page page, SearchBooksQuery query) {
        return bookRepository.search(page == null ? new Page(1, 10) : page,
                query == null ? new SearchBooksQuery("", "", "") : query);
    }
}
