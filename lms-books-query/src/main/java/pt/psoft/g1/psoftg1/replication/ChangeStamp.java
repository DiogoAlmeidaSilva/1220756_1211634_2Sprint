package pt.psoft.g1.psoftg1.replication;

import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.Comparator;

@Getter
@EqualsAndHashCode
@NoArgsConstructor
@AllArgsConstructor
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

    public boolean isNewerThan(ChangeStamp other) {
        return ORDER.compare(this, other) > 0;
    }
}
