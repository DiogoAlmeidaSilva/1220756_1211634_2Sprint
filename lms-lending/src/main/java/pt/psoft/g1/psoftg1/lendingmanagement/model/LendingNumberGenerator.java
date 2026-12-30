package pt.psoft.g1.psoftg1.lendingmanagement.model;

import java.time.Instant;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Replicas do not share a database, so a count of lendings would repeat numbers between them.
 */
final class LendingNumberGenerator {
    private static final long EPOCH = Instant.parse("2026-01-01T00:00:00Z").toEpochMilli();
    private static final int RANDOM_BITS = 12;

    private LendingNumberGenerator() {
    }

    static long generate() {
        final long time = System.currentTimeMillis() - EPOCH;
        return time << RANDOM_BITS | ThreadLocalRandom.current().nextLong(1L << RANDOM_BITS);
    }
}
