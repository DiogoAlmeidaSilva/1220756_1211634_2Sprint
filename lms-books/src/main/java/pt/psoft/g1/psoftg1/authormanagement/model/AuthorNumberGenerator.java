package pt.psoft.g1.psoftg1.authormanagement.model;

import java.time.Instant;
import java.util.concurrent.ThreadLocalRandom;

final class AuthorNumberGenerator {
    private static final long EPOCH = Instant.parse("2026-01-01T00:00:00Z").toEpochMilli();
    private static final int RANDOM_BITS = 12;

    private AuthorNumberGenerator() {
    }

    static long generate() {
        final long time = System.currentTimeMillis() - EPOCH;
        return time << RANDOM_BITS | ThreadLocalRandom.current().nextLong(1L << RANDOM_BITS);
    }
}
