package pt.psoft.g1.psoftg1.lendingmanagement.api;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;
import pt.psoft.g1.psoftg1.bookmanagement.model.Book;
import pt.psoft.g1.psoftg1.bookmanagement.model.BookCopy;
import pt.psoft.g1.psoftg1.bookmanagement.repositories.BookCopyRepository;
import pt.psoft.g1.psoftg1.bookmanagement.repositories.BookRepository;
import pt.psoft.g1.psoftg1.lendingmanagement.model.Lending;
import pt.psoft.g1.psoftg1.lendingmanagement.model.LendingStatus;
import pt.psoft.g1.psoftg1.lendingmanagement.repositories.LendingRepository;
import pt.psoft.g1.psoftg1.lendingmanagement.services.CreateLendingCommand;
import pt.psoft.g1.psoftg1.lendingmanagement.services.LendingCommandService;
import pt.psoft.g1.psoftg1.outbox.OutboxRepository;
import pt.psoft.g1.psoftg1.readermanagement.model.ReaderDetails;
import pt.psoft.g1.psoftg1.readermanagement.repositories.ReaderRepository;

import java.time.LocalDate;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.endsWith;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class LendingControllerTest {
    private static final String BODY = "{\"isbn\":\"9789720706386\",\"readerNumber\":\"2026/1\"}";

    @Autowired MockMvc mvc;
    @Autowired LendingCommandService service;
    @Autowired BookRepository bookRepository;
    @Autowired BookCopyRepository bookCopyRepository;
    @Autowired ReaderRepository readerRepository;
    @Autowired LendingRepository lendingRepository;
    @Autowired OutboxRepository outboxRepository;

    @BeforeEach
    void setUp() {
        bookRepository.save(new Book("9789720706386", "Title"));
        bookCopyRepository.save(new BookCopy(UUID.randomUUID(), "9789720706386"));
        readerRepository.save(new ReaderDetails("2026/1", "manuel@gmail.com"));
        readerRepository.save(new ReaderDetails("2026/2", "other@gmail.com"));
    }

    @Test
    void librarianCreatesLending() throws Exception {
        mvc.perform(post("/api/lendings").contentType("application/json").content(BODY).with(user("maria@gmail.com", "LIBRARIAN")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.bookTitle").value("Title"))
                .andExpect(jsonPath("$._links.book.href").value(endsWith("/api/books/9789720706386")))
                .andExpect(jsonPath("$._links.reader.href").value(endsWith("/api/readers/2026/1")));
    }

    @Test
    void readerCannotCreateLending() throws Exception {
        mvc.perform(post("/api/lendings").contentType("application/json").content(BODY).with(user("manuel@gmail.com", "READER")))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/lendings").contentType("application/json").content(BODY))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void queriesAreNotAccepted() throws Exception {
        final String url = "/api/lendings/" + create().getLendingNumber();
        mvc.perform(get(url).with(user("maria@gmail.com", "LIBRARIAN"))).andExpect(status().isMethodNotAllowed());
    }

    @Test
    void onlyTheOwnerReturnsTheLendingWithTheCurrentVersion() throws Exception {
        final String url = "/api/lendings/" + create().getLendingNumber();
        mvc.perform(patch(url).contentType("application/json").content("{}").with(user("manuel@gmail.com", "READER")))
                .andExpect(status().isBadRequest());
        mvc.perform(patch(url).header("If-Match", "0").contentType("application/json").content("{}")
                .with(user("other@gmail.com", "READER"))).andExpect(status().isForbidden());
        mvc.perform(patch(url).header("If-Match", "7").contentType("application/json").content("{}")
                .with(user("manuel@gmail.com", "READER"))).andExpect(status().isConflict());
        mvc.perform(patch(url).header("If-Match", "0").contentType("application/json").content("{\"commentary\":\"ok\"}")
                .with(user("manuel@gmail.com", "READER"))).andExpect(status().isOk())
                .andExpect(jsonPath("$.returnedDate").isNotEmpty()).andExpect(header().string("ETag", "\"1\""));
    }

    @Test
    void lossOfALendingWithoutCopyIsRefused() throws Exception {
        final LocalDate today = LocalDate.now();
        lendingRepository.saveAndFlush(Lending.withNumber("2026/900", bookRepository.findByIsbn("9789720706386").orElseThrow(),
                readerRepository.findByReaderNumber("2026/1").orElseThrow(), null, today, today.plusDays(15), 200));

        mvc.perform(post("/api/lendings/2026/900/loss").with(user("maria@gmail.com", "LIBRARIAN")))
                .andExpect(status().isConflict())
                .andExpect(content().string(containsString("Lending has no book copy")));
        assertEquals(LendingStatus.ACTIVE, lendingRepository.findByLendingNumber("2026/900").orElseThrow().getStatus());
        assertTrue(outboxRepository.findAll().isEmpty());
    }

    private Lending create() {
        return service.create(new CreateLendingCommand("9789720706386", "2026/1"));
    }

    private static RequestPostProcessor user(String username, String role) {
        return jwt().jwt(token -> token.subject("1," + username)).authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }
}
