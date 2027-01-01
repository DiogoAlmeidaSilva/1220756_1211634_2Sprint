package pt.psoft.g1.psoftg1.replication.seed;

import pt.psoft.g1.psoftg1.usermanagement.api.UserViewAMQP;

import java.util.List;

public record SeedPage(String replicaId, List<UserViewAMQP> users, boolean last) {
}
