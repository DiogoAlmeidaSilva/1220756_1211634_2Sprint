package pt.psoft.g1.psoftg1.bookmanagement.api;

import org.springframework.stereotype.Component;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import pt.psoft.g1.psoftg1.bookmanagement.model.Book;
import pt.psoft.g1.psoftg1.bookmanagement.model.BookAuthor;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Component
public class BookViewMapper {

    public BookView toBookView(Book book) {
        final BookView view = new BookView();
        view.setIsbn(book.getIsbn());
        view.setTitle(book.getTitle());
        view.setDescription(book.getDescription());
        view.setGenre(book.getGenre());
        view.setAuthors(book.getAuthors().stream().map(BookAuthor::getName).toList());
        view.set_links(mapLinks(book));
        return view;
    }

    public List<BookView> toBookView(List<Book> books) {
        return books.stream().map(this::toBookView).toList();
    }

    public BookShortView toBookShortView(Book book) {
        final BookShortView view = new BookShortView();
        view.setTitle(book.getTitle());
        view.setIsbn(book.getIsbn());
        view.set_links(uri("/api/books/{isbn}", book.getIsbn()));
        return view;
    }

    private static Map<String, Object> mapLinks(Book book) {
        final Map<String, Object> links = new HashMap<>();
        links.put("self", uri("/api/books/{isbn}", book.getIsbn()));
        links.put("authors", book.getAuthors().stream()
                .map(author -> Map.of("href", uri("/api/authors/{authorNumber}", author.getAuthorNumber()))).toList());
        links.put("photo", uri("/api/books/{isbn}/photo", book.getIsbn()));
        return links;
    }

    private static String uri(String path, Object id) {
        return ServletUriComponentsBuilder.fromCurrentContextPath().path(path).buildAndExpand(id).toUriString();
    }
}
