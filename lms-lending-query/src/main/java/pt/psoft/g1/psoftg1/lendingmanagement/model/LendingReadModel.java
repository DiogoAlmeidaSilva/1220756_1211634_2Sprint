package pt.psoft.g1.psoftg1.lendingmanagement.model;

import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import pt.psoft.g1.psoftg1.replication.ChangeStamp;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

/**
 * CQRS - Read model. View of the Lending of the command side, with only what the queries need and no business rules. Only
 * {@code LendingProjection} may change it.
 */
@Entity
@Table(name = "LENDING_READ")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // for ORM only
@AllArgsConstructor
public class LendingReadModel {

    // natural key, the same in every instance and in the command side
    @Id
    @Column(name = "LENDING_NUMBER", length = 32)
    private String lendingNumber;

    @ManyToOne(optional = false)
    private BookReadModel book;

    @ManyToOne(optional = false)
    private ReaderReadModel reader;

    @Column(nullable = false)
    private LocalDate startDate;

    @Column(nullable = false)
    private LocalDate limitDate;

    private LocalDate returnedDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private LendingStatus status;

    private UUID bookCopyId;

    private LocalDate lostDate;

    private int fineValuePerDayInCents;

    // version of the lending in the command side
    @Column(nullable = false)
    private Long version;

    @Embedded
    private ChangeStamp changeStamp;

    public boolean isNewerThan(final LendingReadModel other) {
        // a loss is final, whatever the version of the other change
        if ((status == LendingStatus.LOST) != (other.status == LendingStatus.LOST)) {
            return status == LendingStatus.LOST;
        }
        return ChangeStamp.isNewer(version, changeStamp, other.version, other.changeStamp);
    }

    // the following depend on the current date, so they are not stored. They are null when not applicable

    public Integer getDaysUntilReturn() {
        final int days = (int) ChronoUnit.DAYS.between(LocalDate.now(), limitDate);
        return status != LendingStatus.ACTIVE || days < 0 ? null : days;
    }

    public Integer getDaysOverdue() {
        final LocalDate end = switch (status) {
            case ACTIVE -> LocalDate.now();
            case RETURNED -> returnedDate;
            case LOST -> lostDate;
        };
        final int days = (int) ChronoUnit.DAYS.between(limitDate, end);
        return days > 0 ? days : null;
    }

    public Integer getFineValueInCents() {
        final Integer daysOverdue = getDaysOverdue();
        return daysOverdue == null ? null : fineValuePerDayInCents * daysOverdue;
    }
}
