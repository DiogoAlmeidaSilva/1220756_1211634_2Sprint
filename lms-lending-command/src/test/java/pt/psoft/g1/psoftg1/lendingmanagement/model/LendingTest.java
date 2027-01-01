package pt.psoft.g1.psoftg1.lendingmanagement.model;

import org.hibernate.StaleObjectStateException;
import org.junit.jupiter.api.Test;
import pt.psoft.g1.psoftg1.bookmanagement.model.Book;
import pt.psoft.g1.psoftg1.readermanagement.model.ReaderDetails;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class LendingTest {
    private final Book book = new Book("9789720706386", "Title");
    private final ReaderDetails reader = new ReaderDetails("2026/1", "manuel@gmail.com");

    @Test
    void needsBookAndReader() {
        assertThrows(IllegalArgumentException.class, () -> new Lending(null, reader, UUID.randomUUID(), 15, 200));
        assertThrows(IllegalArgumentException.class, () -> new Lending(book, null, UUID.randomUUID(), 15, 200));
    }

    @Test
    void newLendingIsNotOverdue() {
        final Lending lending = new Lending(book, reader, UUID.randomUUID(), 15, 200);
        assertEquals(Optional.of(15), lending.getDaysUntilReturn());
        assertEquals(Optional.empty(), lending.getDaysOverdue());
        assertThrows(IllegalArgumentException.class, () -> new Fine(lending));
    }

    @Test
    void canOnlyBeReturnedOnceAndWithTheCurrentVersion() {
        final Lending lending = new Lending(book, reader, UUID.randomUUID(), 15, 200);
        assertThrows(StaleObjectStateException.class, () -> lending.setReturned(3, null));
        lending.setReturned(0, "good");
        assertEquals("good", lending.getCommentary());
        assertThrows(IllegalArgumentException.class, () -> lending.setReturned(0, null));
    }

    @Test
    void lateLendingHasFine() {
        final LocalDate today = LocalDate.now();
        final Lending lending = Lending.withNumber("2026/5", book, reader, UUID.randomUUID(), today.minusDays(20), today.minusDays(5), 200);
        assertEquals(Optional.of(5), lending.getDaysOverdue());
        assertEquals(1000, new Fine(lending).getCentsValue());
    }
}
