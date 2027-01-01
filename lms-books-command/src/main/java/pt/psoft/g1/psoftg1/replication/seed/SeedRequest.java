package pt.psoft.g1.psoftg1.replication.seed;

public record SeedRequest(String copyId, Kind kind, String after) {
    public enum Kind {
        AUTHORS, BOOKS
    }
}
