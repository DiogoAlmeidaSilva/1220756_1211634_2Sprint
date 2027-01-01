package pt.psoft.g1.psoftg1.replication.seed;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import pt.psoft.g1.psoftg1.authormanagement.api.AuthorViewAMQP;
import pt.psoft.g1.psoftg1.bookmanagement.api.BookViewAMQP;

import java.util.List;

// The command side also sends data that is only for its own replicas
@JsonIgnoreProperties(ignoreUnknown = true)
public record SeedPage(String replicaId, boolean ready, List<AuthorViewAMQP> authors, List<BookViewAMQP> books, boolean last) {
}
