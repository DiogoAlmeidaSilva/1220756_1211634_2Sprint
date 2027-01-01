package pt.psoft.g1.psoftg1.genremanagement.api;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import pt.psoft.g1.psoftg1.genremanagement.model.Genre;

import java.util.Comparator;

/**
 * @param mergedBy
 *            replica where the merge was requested
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record GenreMergedAMQP(String redundantGenre, String targetGenre, Long mergedAt, String mergedBy) {
    private static final Comparator<GenreMergedAMQP> ORDER = Comparator.comparing(GenreMergedAMQP::mergedAt)
            .thenComparing(GenreMergedAMQP::mergedBy);

    public GenreMergedAMQP {
        if (redundantGenre == null || targetGenre == null || mergedAt == null || mergedBy == null)
            throw new IllegalArgumentException("Incomplete genre merge");
        if (redundantGenre.equals(targetGenre))
            throw new IllegalArgumentException("A genre cannot be merged into itself");
    }

    public static GenreMergedAMQP from(Genre genre) {
        return new GenreMergedAMQP(genre.getGenre(), genre.getMergedInto(), genre.getMergedAt(), genre.getMergedBy());
    }

    public boolean isOlderThan(GenreMergedAMQP other) {
        return ORDER.compare(this, other) < 0;
    }
}
