package pt.psoft.g1.psoftg1.replication.seed;

/**
 * Asks for the page of users whose id is greater than the given one
 */
public record SeedRequest(long after) {
}
