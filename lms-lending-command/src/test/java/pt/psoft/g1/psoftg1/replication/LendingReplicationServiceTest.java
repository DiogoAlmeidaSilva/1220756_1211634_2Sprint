package pt.psoft.g1.psoftg1.replication;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import pt.psoft.g1.psoftg1.bookmanagement.api.BookViewAMQP;
import pt.psoft.g1.psoftg1.bookmanagement.repositories.BookRepository;
import pt.psoft.g1.psoftg1.lendingmanagement.api.LendingViewAMQP;
import pt.psoft.g1.psoftg1.lendingmanagement.model.Lending;
import pt.psoft.g1.psoftg1.lendingmanagement.repositories.FineRepository;
import pt.psoft.g1.psoftg1.lendingmanagement.repositories.LendingRepository;
import pt.psoft.g1.psoftg1.outbox.OutboxRepository;
import pt.psoft.g1.psoftg1.readermanagement.api.ReaderViewAMQP;
import pt.psoft.g1.psoftg1.readermanagement.repositories.ReaderRepository;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class LendingReplicationServiceTest {
    private static final String NUMBER = "2026/500";
    private static final String ISBN = "9789720706386";

    @Autowired LendingReplicationService service;
    @Autowired LendingRepository lendingRepository;
    @Autowired FineRepository fineRepository;
    @Autowired BookRepository bookRepository;
    @Autowired ReaderRepository readerRepository;
    @Autowired OutboxRepository outboxRepository;

    @Test
    void lendingCanArriveBeforeItsBookAndReader() {
        assertTrue(service.apply(lending(0L, 10L, null)));
        assertEquals("Old title", bookRepository.findByIsbn(ISBN).orElseThrow().getTitle());

        assertTrue(service.apply(new BookViewAMQP(ISBN, "New title", 0L, null, null, List.of())));
        assertTrue(service.apply(new ReaderViewAMQP("2026/1", "new@gmail.com", 0L, 1L, "r")));
        final Lending lending = lendingRepository.findByLendingNumber(NUMBER).orElseThrow();
        assertEquals("New title", lending.getTitle());
        assertEquals("new@gmail.com", lending.getReaderDetails().getUsername());
        assertTrue(outboxRepository.findAll().isEmpty(), "received events must not be sent again");
    }

    @Test
    void returnKeepsTheVersionOfTheEventAndCreatesFine() {
        service.apply(lending(0L, 10L, null));
        assertTrue(service.apply(lending(1L, 20L, "2026-01-20")));
        assertEquals(1L, lendingRepository.findByLendingNumber(NUMBER).orElseThrow().getVersion());
        assertEquals(800, fineRepository.findByLendingNumber(NUMBER).orElseThrow().getCentsValue());
    }

    @Test
    void ignoresRepeatedAndOlderEvents() {
        assertTrue(service.apply(lending(1L, 20L, "2026-01-20")));
        assertFalse(service.apply(lending(1L, 20L, "2026-01-20")));
        assertFalse(service.apply(lending(0L, 10L, null)));
        assertNotNull(lendingRepository.findByLendingNumber(NUMBER).orElseThrow().getReturnedDate());
    }

    @Test
    void latestOfTwoConcurrentReturnsWinsInAnyOrder() {
        assertTrue(service.apply(lending(1L, 20L, "2026-01-20")));
        assertTrue(service.apply(lending(1L, 21L, "2026-01-21")));
        assertFalse(service.apply(lending(1L, 20L, "2026-01-20")));
        assertEquals("2026-01-21",
                lendingRepository.findByLendingNumber(NUMBER).orElseThrow().getReturnedDate().toString());
        assertEquals(1000, fineRepository.findByLendingNumber(NUMBER).orElseThrow().getCentsValue());
    }

    @Test
    void ignoresOlderBookEvents() {
        assertTrue(service.apply(new BookViewAMQP(ISBN, "v2", 2L, 5L, "a", List.of())));
        assertFalse(service.apply(new BookViewAMQP(ISBN, "v1", 1L, 9L, "a", List.of())));
        assertEquals("v2", bookRepository.findByIsbn(ISBN).orElseThrow().getTitle());
    }

    @Test
    void copiesReadersWithoutVersion() {
        service.copy(new ReaderViewAMQP("2026/1", "manuel@gmail.com", null, null, null));
        service.copy(new ReaderViewAMQP("2026/1", "manuel@gmail.com", null, null, null));
        assertTrue(readerRepository.findByUsername("manuel@gmail.com").isPresent());
    }

    @Test
    void rejectsIncompleteEvents() {
        assertThrows(IllegalArgumentException.class, () -> service.apply(new LendingViewAMQP()));
        assertThrows(IllegalArgumentException.class, () -> service.apply(new BookViewAMQP()));
        assertThrows(IllegalArgumentException.class, () -> service.apply(new ReaderViewAMQP()));
        final LendingViewAMQP badDate = lending(0L, 1L, null);
        badDate.setLimitDate("tomorrow");
        assertThrows(IllegalArgumentException.class, () -> service.apply(badDate));
    }

    private static LendingViewAMQP lending(Long version, Long modifiedAt, String returnedDate) {
        final LendingViewAMQP event = new LendingViewAMQP();
        event.setLendingNumber(NUMBER);
        event.setIsbn(ISBN);
        event.setBookTitle("Old title");
        event.setReaderNumber("2026/1");
        event.setReaderUsername("manuel@gmail.com");
        event.setStartDate("2026-01-01");
        event.setLimitDate("2026-01-16");
        event.setReturnedDate(returnedDate);
        event.setFineValuePerDayInCents(200);
        event.setVersion(version);
        event.setModifiedAt(modifiedAt);
        event.setModifiedBy("replica");
        return event;
    }
}
