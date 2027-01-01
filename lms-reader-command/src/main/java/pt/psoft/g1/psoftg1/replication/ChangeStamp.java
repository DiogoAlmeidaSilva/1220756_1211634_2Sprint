package pt.psoft.g1.psoftg1.replication;

import jakarta.persistence.Embeddable;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.Comparator;

@Embeddable
@Getter
@EqualsAndHashCode
@AllArgsConstructor
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ChangeStamp {
    private static final Comparator<ChangeStamp> ORDER = Comparator
            .comparing(ChangeStamp::getVersion, Comparator.nullsFirst(Comparator.<Long> naturalOrder()))
            .thenComparing(ChangeStamp::getModifiedAt, Comparator.nullsFirst(Comparator.<Long> naturalOrder()))
            .thenComparing(ChangeStamp::getModifiedBy, Comparator.nullsFirst(Comparator.<String> naturalOrder()));

    private Long version;
    private Long modifiedAt;
    private String modifiedBy;

    public static ChangeStamp initial() {
        return new ChangeStamp(0L, null, null);
    }

    public static ChangeStamp createdBy(String replicaId) {
        return new ChangeStamp(0L, System.currentTimeMillis(), replicaId);
    }

    public ChangeStamp changedBy(String replicaId) {
        return new ChangeStamp(version + 1, System.currentTimeMillis(), replicaId);
    }

    /**
     * For a genre merge, which changes many readers at once. It keeps the time of the last change made by a user, so that it
     * does not replace a change that a user made to the same version in another replica. That replica moves its own copy
     * when it receives the merge.
     */
    public ChangeStamp mergedBy(String replicaId) {
        return new ChangeStamp(version + 1, modifiedAt, replicaId);
    }

    public boolean isNewerThan(ChangeStamp other) {
        return ORDER.compare(this, other) > 0;
    }
}
