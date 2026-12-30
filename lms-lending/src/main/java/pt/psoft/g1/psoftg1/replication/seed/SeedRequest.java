package pt.psoft.g1.psoftg1.replication.seed;

public record SeedRequest(Kind kind, String after) {
    public enum Kind {
        READERS, LENDINGS
    }
}
