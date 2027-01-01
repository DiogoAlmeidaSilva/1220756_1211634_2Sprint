package pt.psoft.g1.psoftg1.replication.seed;

import pt.psoft.g1.psoftg1.readermanagement.api.ReaderViewAMQP;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record SeedPage(String replicaId, List<ReaderViewAMQP> readers, boolean last) {
}
