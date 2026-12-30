package pt.psoft.g1.psoftg1.bookmanagement.api;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import pt.psoft.g1.psoftg1.bookmanagement.model.Book;
import pt.psoft.g1.psoftg1.bookmanagement.services.BookService;
import pt.psoft.g1.psoftg1.bookmanagement.services.SearchBooksQuery;
import pt.psoft.g1.psoftg1.shared.api.ListResponse;
import pt.psoft.g1.psoftg1.shared.api.PhotoResponse;
import pt.psoft.g1.psoftg1.shared.services.SearchRequest;

@Tag(name = "Books", description = "Endpoints for reading Books")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/books")
public class BookController {
    private final BookService bookService;
    private final BookViewMapper bookViewMapper;

    @Operation(summary = "Gets Books by title or genre")
    @GetMapping
    public ListResponse<BookView> findBooks(@RequestParam(value = "title", required = false) final String title,
            @RequestParam(value = "genre", required = false) final String genre,
            @RequestParam(value = "authorName", required = false) final String authorName) {
        return new ListResponse<>(bookViewMapper.toBookView(bookService.findBooks(title, genre, authorName)));
    }

    @Operation(summary = "Gets a specific Book by isbn")
    @GetMapping("/{isbn}")
    public ResponseEntity<BookView> findByIsbn(@PathVariable("isbn") final String isbn) {
        final Book book = bookService.findByIsbn(isbn);
        return ResponseEntity.ok().eTag(Long.toString(book.getVersion())).body(bookViewMapper.toBookView(book));
    }

    @Operation(summary = "Gets a book photo")
    @GetMapping("/{isbn}/photo")
    public ResponseEntity<byte[]> getSpecificBookPhoto(@PathVariable("isbn") final String isbn) {
        return PhotoResponse.of(bookService.findByIsbn(isbn).getPhoto());
    }

    @Operation(summary = "Searches Books by title, genre and author name")
    @PostMapping("/search")
    public ListResponse<BookView> searchBooks(@RequestBody final SearchRequest<SearchBooksQuery> request) {
        return new ListResponse<>(
                bookViewMapper.toBookView(bookService.searchBooks(request.getPage(), request.getQuery())));
    }
}
