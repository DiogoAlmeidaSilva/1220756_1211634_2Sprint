package pt.psoft.g1.psoftg1.replication;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.Comparator;

@Embeddable
@Getter
@AllArgsConstructor
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ChangeStamp {
    private static final Comparator<Long> LONGS = Comparator.nullsFirst(Comparator.naturalOrder());
    private static final Comparator<String> STRINGS = Comparator.nullsFirst(Comparator.naturalOrder());

    @Column(name = "MODIFIED_AT")
    private Long modifiedAt;

    @Column(name = "MODIFIED_BY")
    private String modifiedBy;

    public static boolean isNewer(Long version, ChangeStamp stamp, Long otherVersion, ChangeStamp otherStamp) {
        int result = LONGS.compare(version, otherVersion);
        if (result == 0)
            result = LONGS.compare(at(stamp), at(otherStamp));
        if (result == 0)
            result = STRINGS.compare(by(stamp), by(otherStamp));
        return result > 0;
    }

    private static Long at(ChangeStamp stamp) {
        return stamp == null ? null : stamp.modifiedAt;
    }

    private static String by(ChangeStamp stamp) {
        return stamp == null ? null : stamp.modifiedBy;
    }
}
