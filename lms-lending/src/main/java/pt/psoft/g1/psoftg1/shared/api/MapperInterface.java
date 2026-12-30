package pt.psoft.g1.psoftg1.shared.api;

import org.mapstruct.Named;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

public abstract class MapperInterface {

    public <T> String map(final T value) {
        if (value == null)
            return null;
        return value.toString();
    }

    public <T extends Number> Number map(final T value) {
        if (value instanceof Double)
            return value.doubleValue();
        if (value instanceof Integer)
            return value.intValue();
        if (value instanceof Long)
            return value.longValue();
        else
            throw new NumberFormatException("Invalid number format");
    }

    public <T> T mapOpt(final Optional<T> i) {
        return i.orElse(null);
    }

    /**
     * Book lives in lms-books: only the ISBN is known here.
     */
    @Named(value = "bookLink")
    protected Map<String, String> mapBookLink(String isbn) {
        Map<String, String> bookLink = new HashMap<>();
        String bookUri = ServletUriComponentsBuilder.fromCurrentContextPath().path("/api/books/").path(isbn)
                .toUriString();
        bookLink.put("href", bookUri);
        return bookLink;
    }

    @Named(value = "readerLink")
    protected Map<String, String> mapReaderLink(String readerNumber) {
        return link("/api/readers/" + readerNumber);
    }

    @Named(value = "lendingLink")
    protected Map<String, String> mapLendingLink(String lendingNumber) {
        return link("/api/lendings/" + lendingNumber);
    }

    private static Map<String, String> link(String path) {
        return Map.of("href", ServletUriComponentsBuilder.fromCurrentContextPath().path(path).toUriString());
    }
}
