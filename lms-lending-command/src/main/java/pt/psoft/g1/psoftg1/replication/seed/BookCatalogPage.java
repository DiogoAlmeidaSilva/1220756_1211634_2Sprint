package pt.psoft.g1.psoftg1.replication.seed;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import pt.psoft.g1.psoftg1.bookmanagement.api.BookViewAMQP;

import java.util.List;

/**
 * Answer of lms-books to a seed request. It has no books when the replica that answered is not ready yet.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record BookCatalogPage(boolean ready, List<BookViewAMQP> books, boolean last) {
}
