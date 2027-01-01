package pt.psoft.g1.psoftg1.replication;

import lombok.Getter;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class ReplicaIdentity {
    private final ReplicaRepository replicaRepository;

    @Getter
    private final String id;

    public ReplicaIdentity(ReplicaRepository replicaRepository) {
        this.replicaRepository = replicaRepository;
        this.id = replicaRepository.findById(Replica.SINGLE_ROW).orElseGet(this::create).getUuid();
    }

    private Replica create() {
        try {
            return replicaRepository.save(new Replica(UUID.randomUUID().toString()));
        } catch (DataIntegrityViolationException e) {
            return replicaRepository.findById(Replica.SINGLE_ROW).orElseThrow();
        }
    }

    public ChangeStamp newChangeStamp() {
        return new ChangeStamp(System.currentTimeMillis(), id);
    }

    public boolean isInitialized() {
        return replicaRepository.findById(Replica.SINGLE_ROW).orElseThrow().isInitialized();
    }

    public void markInitialized() {
        final Replica replica = replicaRepository.findById(Replica.SINGLE_ROW).orElseThrow();
        replica.setInitialized(true);
        replicaRepository.save(replica);
    }
}
