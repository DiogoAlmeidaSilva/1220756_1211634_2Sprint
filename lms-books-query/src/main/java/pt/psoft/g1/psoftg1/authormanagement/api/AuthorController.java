package pt.psoft.g1.psoftg1.authormanagement.api;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import pt.psoft.g1.psoftg1.authormanagement.model.Author;
import pt.psoft.g1.psoftg1.authormanagement.services.AuthorService;
import pt.psoft.g1.psoftg1.bookmanagement.api.BookView;
import pt.psoft.g1.psoftg1.bookmanagement.api.BookViewMapper;
import pt.psoft.g1.psoftg1.exceptions.NotFoundException;
import pt.psoft.g1.psoftg1.shared.api.ListResponse;
import pt.psoft.g1.psoftg1.shared.api.PhotoResponse;

import java.util.List;

@Tag(name = "Author", description = "Endpoints for reading Authors")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/authors")
public class AuthorController {
    private final AuthorService authorService;
    private final AuthorViewMapper authorViewMapper;
    private final BookViewMapper bookViewMapper;

    @Operation(summary = "Know an author’s detail given its author number")
    @GetMapping("/{authorNumber}")
    public ResponseEntity<AuthorView> findByAuthorNumber(@PathVariable("authorNumber") final Long authorNumber) {
        final Author author = findAuthor(authorNumber);
        return ResponseEntity.ok().eTag(Long.toString(author.getVersion())).body(authorViewMapper.toAuthorView(author));
    }

    @Operation(summary = "Search authors by name")
    @GetMapping
    public ListResponse<AuthorView> findByName(@RequestParam("name") final String name) {
        return new ListResponse<>(authorViewMapper.toAuthorView(authorService.findByName(name)));
    }

    @Operation(summary = "Know the books of an author")
    @GetMapping("/{authorNumber}/books")
    public ListResponse<BookView> getBooksByAuthorNumber(@PathVariable("authorNumber") final Long authorNumber) {
        findAuthor(authorNumber);
        return new ListResponse<>(bookViewMapper.toBookView(authorService.findBooksByAuthorNumber(authorNumber)));
    }

    @Operation(summary = "Gets a author photo")
    @GetMapping("/{authorNumber}/photo")
    public ResponseEntity<byte[]> getSpecificAuthorPhoto(@PathVariable("authorNumber") final Long authorNumber) {
        return PhotoResponse.of(findAuthor(authorNumber).getPhoto());
    }

    @Operation(summary = "Get co-authors and their respective books for a specific author")
    @GetMapping("/{authorNumber}/coauthors")
    public AuthorCoAuthorBooksView getAuthorWithCoAuthors(@PathVariable("authorNumber") final Long authorNumber) {
        final Author author = authorService.findByAuthorNumber(authorNumber)
                .orElseThrow(() -> new NotFoundException("Author not found"));
        final List<CoAuthorView> coAuthors = authorService.findCoAuthorsByAuthorNumber(authorNumber).stream()
                .map(coAuthor -> authorViewMapper.toCoAuthorView(coAuthor,
                        authorService.findBooksByAuthorNumber(coAuthor.getAuthorNumber())))
                .toList();
        return new AuthorCoAuthorBooksView(authorViewMapper.toAuthorView(author), coAuthors);
    }

    private Author findAuthor(Long authorNumber) {
        return authorService.findByAuthorNumber(authorNumber)
                .orElseThrow(() -> new NotFoundException(Author.class, authorNumber));
    }
}
