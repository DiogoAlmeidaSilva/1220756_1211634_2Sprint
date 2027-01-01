package pt.psoft.g1.psoftg1.replication.seed;

import pt.psoft.g1.psoftg1.authormanagement.api.AuthorViewAMQP;
import pt.psoft.g1.psoftg1.bookmanagement.api.BookViewAMQP;

import java.util.List;

public record SeedPage(String replicaId, boolean ready, List<AuthorViewAMQP> authors, List<BookViewAMQP> books, boolean last) {
}
