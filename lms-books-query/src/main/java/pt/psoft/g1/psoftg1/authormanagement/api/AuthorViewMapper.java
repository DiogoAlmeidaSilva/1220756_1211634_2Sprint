package pt.psoft.g1.psoftg1.authormanagement.api;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import pt.psoft.g1.psoftg1.authormanagement.model.Author;
import pt.psoft.g1.psoftg1.bookmanagement.api.BookViewMapper;
import pt.psoft.g1.psoftg1.bookmanagement.model.Book;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class AuthorViewMapper {
    private final BookViewMapper bookViewMapper;

    public AuthorView toAuthorView(Author author) {
        final AuthorView view = new AuthorView();
        view.setAuthorNumber(author.getAuthorNumber());
        view.setName(author.getName());
        view.setBio(author.getBio());
        view.setPhoto(author.getPhoto() == null ? null : author.getPhoto().getFileName());
        view.set_links(mapLinks(author));
        return view;
    }

    public List<AuthorView> toAuthorView(List<Author> authors) {
        return authors.stream().map(this::toAuthorView).toList();
    }

    public CoAuthorView toCoAuthorView(Author author, List<Book> books) {
        return new CoAuthorView(author.getName(), mapLinks(author),
                books.stream().map(bookViewMapper::toBookShortView).toList());
    }

    private static Map<String, Object> mapLinks(Author author) {
        final Map<String, Object> links = new HashMap<>();
        links.put("author", uri("/api/authors/{authorNumber}", author));
        links.put("photo", uri("/api/authors/{authorNumber}/photo", author));
        links.put("booksByAuthor", uri("/api/authors/{authorNumber}/books", author));
        return links;
    }

    private static String uri(String path, Author author) {
        return ServletUriComponentsBuilder.fromCurrentContextPath().path(path).buildAndExpand(author.getAuthorNumber())
                .toUriString();
    }
}
