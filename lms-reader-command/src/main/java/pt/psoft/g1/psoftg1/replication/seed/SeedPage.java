package pt.psoft.g1.psoftg1.replication.seed;

import com.fasterxml.jackson.annotation.JsonInclude;
import pt.psoft.g1.psoftg1.genremanagement.api.GenreMergedAMQP;
import pt.psoft.g1.psoftg1.readermanagement.api.ReaderViewAMQP;

import java.util.List;

/**
 * The last page also has the merged genres, if there are any.
 */
public record SeedPage(String replicaId, List<ReaderViewAMQP> readers,
        @JsonInclude(JsonInclude.Include.NON_EMPTY) List<GenreMergedAMQP> genreMerges, boolean last) {
}
