package pt.psoft.g1.psoftg1.replication;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "REPLICA")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Replica {
    static final int SINGLE_ROW = 1;

    @Id
    private int pk;

    @Column(nullable = false)
    private String uuid;

    @Setter
    private boolean initialized;

    Replica(String uuid) {
        this.pk = SINGLE_ROW;
        this.uuid = uuid;
    }
}
