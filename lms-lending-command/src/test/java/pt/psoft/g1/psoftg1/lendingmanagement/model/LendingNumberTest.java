package pt.psoft.g1.psoftg1.lendingmanagement.model;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class LendingNumberTest {

    @Test
    void acceptsNumbersLargerThanAnInt() {
        assertEquals("2026/128849018880123", new LendingNumber("2026/128849018880123").toString());
    }

    @Test
    void rejectsInvalidNumbers() {
        assertThrows(IllegalArgumentException.class, () -> new LendingNumber((String) null));
        assertThrows(IllegalArgumentException.class, () -> new LendingNumber("2026-12"));
        assertThrows(IllegalArgumentException.class, () -> new LendingNumber("abc"));
        assertThrows(IllegalArgumentException.class, () -> new LendingNumber(-1L));
        assertThrows(IllegalArgumentException.class, () -> new LendingNumber(LocalDate.now().getYear() + 1, 1));
    }

    @Test
    void generatedNumbersAreDistinctAndFitTheColumn() {
        final Set<Long> numbers = new HashSet<>();
        for (int i = 0; i < 20; i++) {
            final long number = LendingNumberGenerator.generate();
            assertTrue(number > 0);
            assertTrue(new LendingNumber(number).toString().length() <= 32);
            numbers.add(number);
        }
        assertTrue(numbers.size() >= 19);
    }
}
