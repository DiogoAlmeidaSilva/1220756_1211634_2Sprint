package pt.psoft.g1.psoftg1.lendingmanagement;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.fridujo.rabbitmq.mock.compatibility.MockConnectionFactoryFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.AmqpAdmin;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.rabbit.connection.CachingConnectionFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.rabbit.listener.SimpleMessageListenerContainer;
import org.springframework.amqp.rabbit.listener.adapter.MessageListenerAdapter;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import pt.psoft.g1.psoftg1.lendingmanagement.api.BookViewAMQP;
import pt.psoft.g1.psoftg1.lendingmanagement.api.LendingViewAMQP;
import pt.psoft.g1.psoftg1.lendingmanagement.api.ReaderViewAMQP;
import pt.psoft.g1.psoftg1.lendingmanagement.model.LendingReadModel;
import pt.psoft.g1.psoftg1.lendingmanagement.repositories.LendingReadRepository;
import pt.psoft.g1.psoftg1.lendingmanagement.services.LendingProjection;
import pt.psoft.g1.psoftg1.lendingmanagement.services.LendingQueryService;
import pt.psoft.g1.psoftg1.replication.ReadModelSeeder;
import pt.psoft.g1.psoftg1.shared.model.BookEvents;
import pt.psoft.g1.psoftg1.shared.model.LendingEvents;

import java.time.LocalDate;
import java.util.function.Predicate;

import static org.hamcrest.Matchers.endsWith;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class LendingQueryTest {
    private static final String NUMBER = "2026/500";
    private static final String URL = "/api/lendings/" + NUMBER;
    private static final String ISBN = "9789720706386";
    private static final String OWNER = "manuel@gmail.com";
    private static final LocalDate TODAY = LocalDate.now();
    private static final RequestPostProcessor LIBRARIAN = user("maria@gmail.com", "LIBRARIAN");

    @TestConfiguration
    static class InMemoryBroker {
        @Bean
        ConnectionFactory connectionFactory() {
            return new CachingConnectionFactory(MockConnectionFactoryFactory.build());
        }
    }

    @Autowired RabbitTemplate template;
    @Autowired AmqpAdmin admin;
    @Autowired Queue lendingsDeadLetterQueue;
    @Autowired MockMvc mvc;
    @Autowired LendingReadRepository repository;
    @Autowired LendingProjection projection;
    @Autowired LendingQueryService service;
    @Autowired ReadModelSeeder seeder;
    @Autowired ObjectMapper objectMapper;
    @Autowired JdbcTemplate jdbc;

    @BeforeEach
    void clean() {
        jdbc.execute("DELETE FROM LENDING_READ");
        jdbc.execute("DELETE FROM BOOK_READ");
        jdbc.execute("DELETE FROM READER_READ");
    }

    @Test
    void eventsAreReflectedInTheQueries() throws Exception {
        send(LendingEvents.EXCHANGE, LendingEvents.LENDING_CREATED, json(NUMBER, 0, TODAY, null));
        await(NUMBER, lending -> true);
        mvc.perform(get(URL).with(LIBRARIAN)).andExpect(status().isOk())
                .andExpect(header().string("ETag", "\"0\""))
                .andExpect(jsonPath("$.lendingNumber").value(NUMBER))
                .andExpect(jsonPath("$.bookTitle").value("Title"))
                .andExpect(jsonPath("$.daysUntilReturn").value(15))
                .andExpect(jsonPath("$.fineValueInCents").isEmpty())
                .andExpect(jsonPath("$._links.self.href").value(endsWith(URL)))
                .andExpect(jsonPath("$._links.book.href").value(endsWith("/api/books/" + ISBN)))
                .andExpect(jsonPath("$._links.reader.href").value(endsWith("/api/readers/2026/1")));

        send(LendingEvents.EXCHANGE, LendingEvents.LENDING_RETURNED, json(NUMBER, 1, TODAY, TODAY));
        await(NUMBER, lending -> lending.getReturnedDate() != null);
        mvc.perform(get(URL).with(LIBRARIAN)).andExpect(header().string("ETag", "\"1\""))
                .andExpect(jsonPath("$.returnedDate").value(TODAY.toString()))
                .andExpect(jsonPath("$.daysUntilReturn").isEmpty());

        // with the fields that lms-books sends and this service does not use
        send(BookEvents.EXCHANGE, BookEvents.BOOK_UPDATED, "{\"isbn\":\"" + ISBN
                + "\",\"title\":\"New title\",\"genre\":\"g\",\"version\":3,\"modifiedAt\":1,\"modifiedBy\":\"r\"}");
        await(NUMBER, lending -> lending.getBook().getTitle().equals("New title"));
    }

    @Test
    void invalidEventsGoToTheDeadLetterQueueAndDoNotStopTheOthers() throws Exception {
        send(LendingEvents.EXCHANGE, LendingEvents.LENDING_CREATED, "{\"lendingNumber\":\"2026/1\"}");
        send(LendingEvents.EXCHANGE, LendingEvents.LENDING_CREATED, json(NUMBER, 0, TODAY, null));
        await(NUMBER, lending -> true);
        assertNotNull(template.receive(lendingsDeadLetterQueue.getName(), 5000));
        assertTrue(repository.findById("2026/1").isEmpty());
    }

    @Test
    void onlyTheReaderOfTheLendingOrALibrarianSeesIt() throws Exception {
        projection.apply(lending(NUMBER, 0, TODAY, null));
        mvc.perform(get(URL).with(user(OWNER, "READER"))).andExpect(status().isOk());
        mvc.perform(get(URL).with(user("other@gmail.com", "READER"))).andExpect(status().isForbidden());
        mvc.perform(get(URL)).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/lendings/2026/501").with(LIBRARIAN)).andExpect(status().isNotFound());
        mvc.perform(get("/api/lendings/avgDuration").with(user(OWNER, "READER"))).andExpect(status().isForbidden());
    }

    @Test
    void commandsAreNotAccepted() throws Exception {
        mvc.perform(patch(URL).contentType("application/json").content("{}").with(user(OWNER, "READER")))
                .andExpect(status().isMethodNotAllowed());
    }

    @Test
    void overdueSearchAndAverageWork() throws Exception {
        final String page = "{\"number\":1,\"limit\":10}";
        mvc.perform(get("/api/lendings/avgDuration").with(LIBRARIAN))
                .andExpect(jsonPath("$.lendingsAverageDuration").value(0.0));
        mvc.perform(get("/api/lendings/overdue").contentType("application/json").content(page).with(LIBRARIAN))
                .andExpect(status().isNotFound());

        projection.apply(lending(NUMBER, 0, TODAY.minusDays(20), null));
        projection.apply(lending("2026/501", 0, TODAY, null));
        mvc.perform(get("/api/lendings/overdue").contentType("application/json").content(page).with(LIBRARIAN))
                .andExpect(status().isOk()).andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].lendingNumber").value(NUMBER))
                .andExpect(jsonPath("$.items[0].daysOverdue").value(5))
                .andExpect(jsonPath("$.items[0].fineValueInCents").value(1000));

        projection.apply(lending(NUMBER, 1, TODAY.minusDays(20), TODAY));
        mvc.perform(get("/api/lendings/avgDuration").with(LIBRARIAN))
                .andExpect(jsonPath("$.lendingsAverageDuration").value(20.0));
        assertEquals(20.0, service.getAvgLendingDurationByIsbn(ISBN));
        assertEquals(0.0, service.getAvgLendingDurationByIsbn("9789723716160"));

        search("{\"readerNumber\":\"2026/1\",\"isbn\":\"" + ISBN + "\"}", 2);
        search("{\"returned\":true}", 1);
        search("{\"returned\":false}", 1);
        search("{\"startDate\":\"" + TODAY.minusDays(1) + "\"}", 1);
        search("{\"endDate\":\"" + TODAY.minusDays(1) + "\"}", 1);
        search("{\"readerNumber\":\"2026/2\"}", 0);
    }

    @Test
    void repeatedAndOlderDataIsIgnored() {
        projection.apply(lending(NUMBER, 1, TODAY, TODAY));
        projection.apply(lending(NUMBER, 0, TODAY, null));
        assertEquals(TODAY, repository.findById(NUMBER).orElseThrow().getReturnedDate());

        projection.apply(new BookViewAMQP(ISBN, "v2", 2L, 5L, "a"));
        projection.apply(new BookViewAMQP(ISBN, "v1", 1L, 9L, "a"));
        projection.apply(new ReaderViewAMQP("2026/1", "new@gmail.com", 0L, 1L, "a"));
        projection.apply(new ReaderViewAMQP("2026/1", "old@gmail.com", null, null, null));
        final LendingReadModel lending = repository.findById(NUMBER).orElseThrow();
        assertEquals("v2", lending.getBook().getTitle());
        assertEquals("new@gmail.com", lending.getReader().getUsername());
    }

    @Test
    void lendingsThatAlreadyExistInTheCommandSideAreCopied() {
        admin.declareQueue(new Queue(LendingEvents.SEED_QUEUE));
        final SimpleMessageListenerContainer commandSide = new SimpleMessageListenerContainer(
                template.getConnectionFactory());
        commandSide.setQueueNames(LendingEvents.SEED_QUEUE);
        commandSide.setMessageListener(new MessageListenerAdapter(new Object() {
            // same format as the SeedPage of lms-lending-command
            @SuppressWarnings("unused")
            public String handleMessage(final String json) throws Exception {
                final var request = objectMapper.readTree(json);
                final String after = request.get("after").asText();
                String readers = "";
                String lendings = "";
                boolean last = true;
                if (request.get("kind").asText().equals("READERS")) {
                    readers = "{\"readerNumber\":\"2026/1\",\"username\":\"" + OWNER
                            + "\",\"version\":null,\"modifiedAt\":null,\"modifiedBy\":null}";
                } else {
                    last = !after.isEmpty();
                    lendings = last ? json("2026/601", 1, TODAY, TODAY) : json("2026/600", 0, TODAY, null);
                }
                return "{\"replicaId\":\"r\",\"readers\":[" + readers + "],\"lendings\":[" + lendings + "],\"last\":"
                        + last + "}";
            }
        }));
        commandSide.start();
        try {
            seeder.seedLater();
        } finally {
            commandSide.stop();
        }
        assertNull(repository.findById("2026/600").orElseThrow().getReturnedDate());
        assertEquals(TODAY, repository.findById("2026/601").orElseThrow().getReturnedDate());
    }

    private void search(final String query, final int results) throws Exception {
        mvc.perform(post("/api/lendings/search").contentType("application/json")
                .content("{\"page\":{\"number\":1,\"limit\":10},\"query\":" + query + "}").with(LIBRARIAN))
                .andExpect(status().isOk()).andExpect(jsonPath("$.items.length()").value(results));
    }

    private void send(final String exchange, final String event, final String json) {
        template.convertAndSend(exchange, event, json);
    }

    private LendingViewAMQP lending(final String number, final int version, final LocalDate start,
            final LocalDate returned) {
        try {
            return objectMapper.readValue(json(number, version, start, returned), LendingViewAMQP.class);
        } catch (final Exception ex) {
            throw new IllegalStateException(ex);
        }
    }

    // same format as the LendingViewAMQP of lms-lending-command
    private static String json(final String number, final int version, final LocalDate start, final LocalDate returned) {
        return String.format("""
                {"lendingNumber":"%s","isbn":"%s","bookTitle":"Title","readerNumber":"2026/1","readerUsername":"%s",
                 "startDate":"%s","limitDate":"%s","returnedDate":%s,"commentary":null,"fineValuePerDayInCents":200,
                 "version":%d,"modifiedAt":1,"modifiedBy":"r"}""", number, ISBN, OWNER, start, start.plusDays(15),
                returned == null ? null : "\"" + returned + "\"", version);
    }

    private void await(final String number, final Predicate<LendingReadModel> condition) throws InterruptedException {
        for (int i = 0; i < 100 && repository.findById(number).filter(condition).isEmpty(); i++) {
            Thread.sleep(100);
        }
        assertTrue(repository.findById(number).filter(condition).isPresent(), "The event was not handled");
    }

    private static RequestPostProcessor user(final String username, final String role) {
        return jwt().jwt(token -> token.subject("1," + username)).authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }
}
