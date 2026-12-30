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
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "outbox_event_seq")
    @SequenceGenerator(name = "outbox_event_seq", sequenceName = "outbox_event_seq", allocationSize = 1)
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
