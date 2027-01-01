package pt.psoft.g1.psoftg1.outbox;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.UUID;

@Entity
@Table(name = "OUTBOX_EVENT")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class OutboxEvent {
    private static final int PAYLOAD_MAX_LENGTH = 1_000_000;

    @Id
    // Each sequence value would need a second connection, because MySQL has no sequences
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String messageId;

    @Column(nullable = false)
    private String type;

    @Column(nullable = false, length = PAYLOAD_MAX_LENGTH)
    private String payload;

    public OutboxEvent(String type, String payload) {
        this.messageId = UUID.randomUUID().toString();
        this.type = type;
        this.payload = payload;
    }
}
