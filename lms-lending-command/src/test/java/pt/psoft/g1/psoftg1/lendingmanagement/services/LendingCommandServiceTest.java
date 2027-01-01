package pt.psoft.g1.psoftg1.lendingmanagement.services;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.transaction.annotation.Transactional;
import pt.psoft.g1.psoftg1.bookmanagement.model.Book;
import pt.psoft.g1.psoftg1.bookmanagement.model.BookCopy;
import pt.psoft.g1.psoftg1.bookmanagement.repositories.BookCopyRepository;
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

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class LendingCommandServiceTest {
    private static final String ISBN = "9789720706386";
    private static final String READER = "2026/1";
    private static final String USERNAME = "manuel@gmail.com";

    @Autowired LendingCommandService service;
    @Autowired LendingRepository lendingRepository;
    @Autowired FineRepository fineRepository;
    @Autowired BookRepository bookRepository;
    @Autowired BookCopyRepository bookCopyRepository;
    @Autowired ReaderRepository readerRepository;
    @Autowired OutboxRepository outboxRepository;

    private Book book;
    private ReaderDetails reader;

    @BeforeEach
    void setUp() {
        book = bookRepository.save(new Book(ISBN, "Title"));
        for (int i = 0; i < 4; i++)
            bookCopyRepository.save(new BookCopy(UUID.randomUUID(), ISBN));
        reader = readerRepository.save(new ReaderDetails(READER, USERNAME));
    }

    @Test
    void createStoresTheEventInTheOutbox() throws Exception {
        final Lending lending = service.create(new CreateLendingCommand(ISBN, READER));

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

        service.returnLending(new ReturnLendingCommand("2026/900", USERNAME, "late", late.getVersion()));

        assertEquals(1000, fineRepository.findByLendingNumber("2026/900").orElseThrow().getCentsValue());
        final LendingViewAMQP event = onlyEvent(LendingEvents.LENDING_RETURNED);
        assertEquals(1L, event.getVersion());
        assertEquals("late", event.getCommentary());
        assertEquals(LocalDate.now().toString(), event.getReturnedDate());
    }

    @Test
    void refusesReaderWithLateBook() {
        late("2026/901");
        assertThrows(LendingForbiddenException.class, () -> service.create(new CreateLendingCommand(ISBN, READER)));
        assertTrue(outboxRepository.findAll().isEmpty());
    }

    @Test
    void refusesFourthLending() {
        for (int i = 0; i < 3; i++)
            service.create(new CreateLendingCommand(ISBN, READER));
        assertThrows(LendingForbiddenException.class, () -> service.create(new CreateLendingCommand(ISBN, READER)));
    }

    @Test
    void refusesUnknownBookAndReader() {
        assertThrows(NotFoundException.class, () -> service.create(new CreateLendingCommand("9789723716160", READER)));
        assertThrows(NotFoundException.class, () -> service.create(new CreateLendingCommand(ISBN, "2026/77")));
    }

    @Test
    void onlyTheReaderOfTheLendingReturnsIt() {
        final Lending late = late("2026/902");
        assertThrows(AccessDeniedException.class, () -> service.returnLending(
                new ReturnLendingCommand("2026/902", "other@gmail.com", null, late.getVersion())));
        assertThrows(NotFoundException.class,
                () -> service.returnLending(new ReturnLendingCommand("2026/903", USERNAME, null, 0)));
        assertNull(late.getReturnedDate());
        assertTrue(outboxRepository.findAll().isEmpty());
    }

    private Lending late(String number) {
        final LocalDate today = LocalDate.now();
        return lendingRepository.saveAndFlush(
                Lending.withNumber(number, book, reader, UUID.randomUUID(), today.minusDays(20), today.minusDays(5), 200));
    }

    private LendingViewAMQP onlyEvent(String type) throws Exception {
        final List<OutboxEvent> events = outboxRepository.findAll();
        assertEquals(1, events.size());
        assertEquals(type, events.get(0).getType());
        return new ObjectMapper().readValue(events.get(0).getPayload(), LendingViewAMQP.class);
    }
}
