package pt.psoft.g1.psoftg1.replication;

import lombok.Getter;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class ReplicaIdentity {
    private final MongoTemplate mongoTemplate;

    @Getter
    private final String id;

    public ReplicaIdentity(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
        final Replica replica = find();
        this.id = replica != null ? replica.getUuid() : create().getUuid();
    }

    private Replica create() {
        try {
            return mongoTemplate.insert(new Replica(Replica.SINGLE_DOCUMENT, UUID.randomUUID().toString(), false));
        } catch (DuplicateKeyException e) {
            return find();
        }
    }

    private Replica find() {
        return mongoTemplate.findById(Replica.SINGLE_DOCUMENT, Replica.class);
    }

    public boolean isInitialized() {
        return find().isInitialized();
    }

    public void markInitialized() {
        mongoTemplate.save(new Replica(Replica.SINGLE_DOCUMENT, id, true));
    }
}
