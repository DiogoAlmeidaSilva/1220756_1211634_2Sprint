package pt.psoft.g1.psoftg1.replication.seed;

import pt.psoft.g1.psoftg1.readermanagement.api.LendingLostAMQP;
import pt.psoft.g1.psoftg1.readermanagement.api.ReaderViewAMQP;

import java.util.List;

public record SeedPage(String replicaId, List<ReaderViewAMQP> readers, List<LendingLostAMQP> blocks, boolean last) {
}
