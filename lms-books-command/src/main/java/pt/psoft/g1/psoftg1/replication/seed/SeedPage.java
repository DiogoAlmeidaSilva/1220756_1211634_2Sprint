package pt.psoft.g1.psoftg1.replication.seed;

import com.fasterxml.jackson.annotation.JsonInclude;
import pt.psoft.g1.psoftg1.authormanagement.api.AuthorViewAMQP;
import pt.psoft.g1.psoftg1.bookmanagement.api.BookViewAMQP;
import pt.psoft.g1.psoftg1.genremanagement.api.GenreMergedAMQP;

import java.util.List;

/**
 * The last page of books also has the merged genres, if there are any.
 */
public record SeedPage(String replicaId, boolean ready, List<AuthorViewAMQP> authors, List<BookViewAMQP> books,
        @JsonInclude(JsonInclude.Include.NON_EMPTY) List<GenreMergedAMQP> genreMerges, boolean last) {
}
