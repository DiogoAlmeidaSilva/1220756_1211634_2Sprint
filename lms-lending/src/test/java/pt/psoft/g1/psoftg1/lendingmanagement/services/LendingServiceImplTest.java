package pt.psoft.g1.psoftg1.lendingmanagement.services;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import pt.psoft.g1.psoftg1.bookmanagement.model.Book;
import pt.psoft.g1.psoftg1.bookmanagement.repositories.BookRepository;
import pt.psoft.g1.psoftg1.exceptions.LendingForbiddenException;
import pt.psoft.g1.psoftg1.exceptions.NotFoundException;
import pt.psoft.g1.psoftg1.lendingmanagement.api.LendingViewAMQP;
import pt.psoft.g1.psoftg1.lendingmanagement.model.Lending;
import pt.psoft.g1.psoftg1.lendingmanagement.repositories.FineRepository;
import pt.psoft.g1.psoftg1.lendingmanagement.repositories.LendingRepository;
import pt.psoft.g1.psoftg1.outbox.OutboxEvent;
import pt.psoft.g1.psoftg1.outbox.OutboxRepository;
import pt.psoft.g1.psoftg1.readermanagement.model.ReaderDetails;
import pt.psoft.g1.psoftg1.readermanagement.repositories.ReaderRepository;
import pt.psoft.g1.psoftg1.shared.model.LendingEvents;
import pt.psoft.g1.psoftg1.shared.services.Page;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class LendingServiceImplTest {
    private static final String ISBN = "9789720706386";
    private static final String READER = "2026/1";

    @Autowired LendingService service;
    @Autowired LendingRepository lendingRepository;
    @Autowired FineRepository fineRepository;
    @Autowired BookRepository bookRepository;
    @Autowired ReaderRepository readerRepository;
    @Autowired OutboxRepository outboxRepository;

    private Book book;
    private ReaderDetails reader;

    @BeforeEach
    void setUp() {
        book = bookRepository.save(new Book(ISBN, "Title"));
        reader = readerRepository.save(new ReaderDetails(READER, "manuel@gmail.com"));
    }

    @Test
    void createStoresTheEventInTheOutbox() throws Exception {
        final Lending lending = service.create(new CreateLendingRequest(ISBN, READER));

        final LendingViewAMQP event = onlyEvent(LendingEvents.LENDING_CREATED);
        assertEquals(lending.getLendingNumber(), event.getLendingNumber());
        assertEquals("Title", event.getBookTitle());
        assertEquals("manuel@gmail.com", event.getReaderUsername());
        assertEquals(LocalDate.now().toString(), event.getStartDate());
        assertEquals(0L, event.getVersion());
        assertNotNull(event.getModifiedBy());
    }

    @Test
    void lateReturnCreatesFineAndSendsTheNewVersion() throws Exception {
        final Lending late = late("2026/900");

        service.setReturned("2026/900", new SetLendingReturnedRequest("late"), late.getVersion());

        assertEquals(1000, fineRepository.findByLendingNumber("2026/900").orElseThrow().getCentsValue());
        final LendingViewAMQP event = onlyEvent(LendingEvents.LENDING_RETURNED);
        assertEquals(1L, event.getVersion());
        assertEquals("late", event.getCommentary());
        assertEquals(LocalDate.now().toString(), event.getReturnedDate());
    }

    @Test
    void refusesReaderWithLateBook() {
        late("2026/901");
        assertThrows(LendingForbiddenException.class, () -> service.create(new CreateLendingRequest(ISBN, READER)));
        assertTrue(outboxRepository.findAll().isEmpty());
    }

    @Test
    void refusesFourthLending() {
        for (int i = 0; i < 3; i++)
            service.create(new CreateLendingRequest(ISBN, READER));
        assertThrows(LendingForbiddenException.class, () -> service.create(new CreateLendingRequest(ISBN, READER)));
    }

    @Test
    void refusesUnknownBookAndReader() {
        assertThrows(NotFoundException.class, () -> service.create(new CreateLendingRequest("9789723716160", READER)));
        assertThrows(NotFoundException.class, () -> service.create(new CreateLendingRequest(ISBN, "2026/77")));
    }

    @Test
    void queriesWork() {
        assertEquals(0.0, service.getAverageDuration());
        final Lending late = late("2026/902");
        assertEquals(List.of(late), service.getOverdue(new Page(1, 10)));
        assertEquals(1, service.searchLendings(new Page(1, 10),
                new SearchLendingQuery(READER, ISBN, false, null, null)).size());

        service.setReturned("2026/902", new SetLendingReturnedRequest(), late.getVersion());
        assertEquals(20.0, service.getAverageDuration());
        assertEquals(20.0, service.getAvgLendingDurationByIsbn(ISBN));
        assertEquals(0.0, service.getAvgLendingDurationByIsbn("9789723716160"));
    }

    private Lending late(String number) {
        final LocalDate today = LocalDate.now();
        return lendingRepository.saveAndFlush(
                Lending.withNumber(number, book, reader, today.minusDays(20), today.minusDays(5), 200));
    }

    private LendingViewAMQP onlyEvent(String type) throws Exception {
        final List<OutboxEvent> events = outboxRepository.findAll();
        assertEquals(1, events.size());
        assertEquals(type, events.get(0).getType());
        return new ObjectMapper().readValue(events.get(0).getPayload(), LendingViewAMQP.class);
    }
}
