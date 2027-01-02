package pt.psoft.g1.psoftg1.readermanagement;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.fridujo.rabbitmq.mock.compatibility.MockConnectionFactoryFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.connection.CachingConnectionFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpMethod;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.support.TransactionTemplate;
import pt.psoft.g1.psoftg1.readermanagement.api.ReaderViewAMQP;
import pt.psoft.g1.psoftg1.readermanagement.model.Membership;
import pt.psoft.g1.psoftg1.readermanagement.model.MembershipStatus;
import pt.psoft.g1.psoftg1.readermanagement.model.ReaderDetails;
import pt.psoft.g1.psoftg1.readermanagement.repositories.ReaderRepository;
import pt.psoft.g1.psoftg1.readermanagement.services.CreateReaderRequest;
import pt.psoft.g1.psoftg1.readermanagement.services.MembershipService;
import pt.psoft.g1.psoftg1.readermanagement.services.ReaderAccountService;
import pt.psoft.g1.psoftg1.readermanagement.services.ReaderService;
import pt.psoft.g1.psoftg1.replication.ReaderEventFactory;
import pt.psoft.g1.psoftg1.replication.ReaderReplicationService;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Closure of a membership, with an in-memory RabbitMQ where the test plays the part of lms-lending-command and
 * lms-authN+users-command.
 */
@SpringBootTest(properties = { "spring.datasource.url=jdbc:h2:mem:memberships", "spring.sql.init.mode=never",
        "spring.jpa.hibernate.ddl-auto=create-drop", "file.upload-dir=target/test-uploads", "lms.outbox.delay=50ms" })
@AutoConfigureMockMvc
class MembershipClosureTest {
    private static final String CLOSURES = "LMS.lendings.membership-closures";
    private static final String ACCOUNTS = "LMS.users.reader-accounts";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private RabbitTemplate rabbitTemplate;
    @Autowired
    private ReaderRepository readers;
    @Autowired
    private ReaderService readerService;
    @Autowired
    private ReaderAccountService accountService;
    @Autowired
    private MembershipService membershipService;
    @Autowired
    private ReaderEventFactory eventFactory;
    @Autowired
    private ReaderReplicationService replicationService;
    @Autowired
    private TransactionTemplate transaction;

    private final ObjectMapper objectMapper = new ObjectMapper();

    /** The closures that a test leaves waiting would be sent again in the other tests. */
    @AfterEach
    void completePendingClosures() {
        readers.findByClosureSentAtLessThanEqual(System.currentTimeMillis())
                .forEach(reader -> membershipService.completeClosure(reader.getPendingClosureId()));
    }

    @Test
    void membershipIsClosedAfterTheLendingsAreVerifiedAndTheAccountIsDisabled() throws Exception {
        final String number = createReader("ana@mail.com");

        close(number, librarian()).andExpect(status().isAccepted())
                .andExpect(jsonPath("$.membershipStatus").value("CLOSING"));

        final JsonNode request = receive(CLOSURES);
        final String closureId = request.get("closureId").asText();
        assertEquals(number, request.get("readerNumber").asText());
        assertEquals("ana@mail.com", request.get("username").asText());
        assertEquals("CLOSING", request.get("membership").get("status").asText());
        assertNull(rabbitTemplate.receive(ACCOUNTS, 500), "the lendings were not verified yet");

        answer("LMS.lendings", "MEMBERSHIP_CLOSURE_APPROVED", closureId, null);
        final JsonNode disable = receive(ACCOUNTS);
        assertEquals("ana@mail.com", disable.get("username").asText());
        assertEquals(closureId, disable.get("closureId").asText());
        assertEquals(readers.findByReaderNumber(number).orElseThrow().getAccountId(), disable.get("accountId").asLong());
        assertEquals(MembershipStatus.DISABLING_ACCOUNT, membershipOf(number).getStatus());

        answer("LMS.users", "READER_ACCOUNT_DISABLED", closureId, null);
        awaitStatus(number, MembershipStatus.CLOSED);

        close(number, librarian()).andExpect(status().isConflict());
        // the token of the reader can still be valid
        mockMvc.perform(multipart(HttpMethod.PATCH, "/api/readers").param("fullName", "Other Name")
                .param("marketing", "false").param("thirdParty", "false").header("If-Match", "0")
                .with(reader("ana@mail.com"))).andExpect(status().isConflict());
        assertEquals("Ana Silva", readers.findByReaderNumber(number).orElseThrow().getName());
    }

    @Test
    void refusedClosureLeavesTheMembershipActive() throws Exception {
        final String number = createReader("rui@mail.com");
        close(number, librarian()).andExpect(status().isAccepted());

        answer("LMS.lendings", "MEMBERSHIP_CLOSURE_REFUSED", receive(CLOSURES).get("closureId").asText(),
                "Reader has active lendings");
        awaitStatus(number, MembershipStatus.ACTIVE);
        assertEquals("Reader has active lendings", membershipOf(number).getClosureRefusal());
        assertNull(rabbitTemplate.receive(ACCOUNTS, 500));

        // the reader can be changed with the ETag of lms-reader-query, which has the version of the membership
        mockMvc.perform(multipart(HttpMethod.PATCH, "/api/readers").param("fullName", "Rui Costa")
                .param("marketing", "false").param("thirdParty", "false").header("If-Match", "\"0.2\"")
                .with(reader("rui@mail.com"))).andExpect(status().isOk());

        // it can be requested again
        close(number, librarian()).andExpect(status().isAccepted())
                .andExpect(jsonPath("$.closureRefusal").doesNotExist());
        receive(CLOSURES);
    }

    @Test
    void answersToAnInterruptedRequestAreIgnored() throws Exception {
        final String number = createReader("eva@mail.com");
        close(number, librarian()).andExpect(status().isAccepted());
        final String interrupted = receive(CLOSURES).get("closureId").asText();
        close(number, librarian()).andExpect(status().isAccepted());
        final String current = receive(CLOSURES).get("closureId").asText();

        answer("LMS.lendings", "MEMBERSHIP_CLOSURE_REFUSED", interrupted, "Reader has active lendings");
        answer("LMS.lendings", "MEMBERSHIP_CLOSURE_APPROVED", current, null);

        assertEquals(current, receive(ACCOUNTS).get("closureId").asText());
        assertEquals(MembershipStatus.DISABLING_ACCOUNT, membershipOf(number).getStatus());
    }

    @Test
    void approvedClosureCanOnlyBeCompleted() throws Exception {
        final String number = createReader("gil@mail.com");
        close(number, librarian()).andExpect(status().isAccepted());
        answer("LMS.lendings", "MEMBERSHIP_CLOSURE_APPROVED", receive(CLOSURES).get("closureId").asText(), null);
        receive(ACCOUNTS);

        // the account may already be disabled, so the lendings are not verified again
        close(number, librarian()).andExpect(status().isAccepted())
                .andExpect(jsonPath("$.membershipStatus").value("DISABLING_ACCOUNT"));
        final String closureId = receive(ACCOUNTS).get("closureId").asText();
        assertNull(rabbitTemplate.receive(CLOSURES, 500));

        answer("LMS.lendings", "MEMBERSHIP_CLOSURE_REFUSED", closureId, "Reader has active lendings");
        answer("LMS.users", "READER_ACCOUNT_DISABLED", closureId, null);
        awaitStatus(number, MembershipStatus.CLOSED);
    }

    @Test
    void requestsWithoutAnswerAreSentAgain() throws Exception {
        final String number = createReader("noa@mail.com");
        close(number, librarian()).andExpect(status().isAccepted());
        final String closureId = receive(CLOSURES).get("closureId").asText();

        membershipService.resendRequestsSentBefore(System.currentTimeMillis() - 60_000);
        assertNull(rabbitTemplate.receive(CLOSURES, 500), "it was sent less than one minute ago");
        membershipService.resendRequestsSentBefore(System.currentTimeMillis());
        assertEquals(closureId, receive(CLOSURES).get("closureId").asText());

        // both requests are answered, but the account is only disabled once
        answer("LMS.lendings", "MEMBERSHIP_CLOSURE_APPROVED", closureId, null);
        answer("LMS.lendings", "MEMBERSHIP_CLOSURE_APPROVED", closureId, null);
        assertEquals(closureId, receive(ACCOUNTS).get("closureId").asText());
        assertNull(rabbitTemplate.receive(ACCOUNTS, 500));
        membershipService.resendRequestsSentBefore(System.currentTimeMillis());
        assertEquals(closureId, receive(ACCOUNTS).get("closureId").asText());

        answer("LMS.users", "READER_ACCOUNT_DISABLED", closureId, null);
        awaitStatus(number, MembershipStatus.CLOSED);
        membershipService.resendRequestsSentBefore(System.currentTimeMillis());
        assertNull(rabbitTemplate.receive(ACCOUNTS, 500));
    }

    @Test
    void simultaneousChangeInAnotherReplicaDoesNotUndoTheClosure() throws Exception {
        final String number = createReader("ivo@mail.com");
        final ReaderViewAMQP change = transaction
                .execute(status -> eventFactory.toEvent(readers.findByReaderNumber(number).orElseThrow()));
        change.setFullName("Ivo Costa");
        change.setVersion(change.getVersion() + 1);
        change.setModifiedBy("other replica");
        close(number, librarian()).andExpect(status().isAccepted());
        receive(CLOSURES);

        assertTrue(replicationService.apply(change));
        assertEquals("Ivo Costa", readers.findByReaderNumber(number).orElseThrow().getName());
        assertEquals(MembershipStatus.CLOSING, membershipOf(number).getStatus());

        // and the other replica learns about the closure, without losing its change
        final ReaderViewAMQP closing = transaction
                .execute(status -> eventFactory.toEvent(readers.findByReaderNumber(number).orElseThrow()));
        assertEquals(MembershipStatus.CLOSING, closing.getMembership().status());
        assertFalse(replicationService.apply(closing), "already known");
    }

    @Test
    void onlyLibrariansCloseMembershipsOfExistingReaders() throws Exception {
        final String number = createReader("lia@mail.com");
        final String[] parts = number.split("/");
        mockMvc.perform(post("/api/readers/{year}/{seq}/closure", parts[0], parts[1]))
                .andExpect(status().isUnauthorized());
        close(number, jwt().authorities(new SimpleGrantedAuthority("ROLE_READER"))).andExpect(status().isForbidden());
        close("2020/1", librarian()).andExpect(status().isNotFound());

        final String pending = createPendingReader("pending@mail.com").getReaderNumber();
        close(pending, librarian()).andExpect(status().isConflict());
        assertEquals(MembershipStatus.ACTIVE, membershipOf(number).getStatus());
    }

    private String createReader(String username) {
        final ReaderDetails reader = createPendingReader(username);
        accountService.confirm(reader.getPendingAccountId());
        return reader.getReaderNumber();
    }

    private ReaderDetails createPendingReader(String username) {
        final CreateReaderRequest request = new CreateReaderRequest();
        request.setUsername(username);
        request.setPassword("Test12345_");
        request.setFullName("Ana Silva");
        request.setBirthDate("2000-01-01");
        request.setPhoneNumber("919191919");
        request.setGdpr(true);
        final ReaderDetails reader = readerService.create(request, null);
        assertNotNull(rabbitTemplate.receive(ACCOUNTS, 10_000), "The account was not requested");
        return reader;
    }

    private ResultActions close(String number, JwtRequestPostProcessor user) throws Exception {
        final String[] parts = number.split("/");
        return mockMvc.perform(post("/api/readers/{year}/{seq}/closure", parts[0], parts[1]).with(user));
    }

    private static JwtRequestPostProcessor reader(String username) {
        return jwt().jwt(token -> token.subject("1," + username)).authorities(new SimpleGrantedAuthority("ROLE_READER"));
    }

    private static JwtRequestPostProcessor librarian() {
        return jwt().authorities(new SimpleGrantedAuthority("ROLE_LIBRARIAN"));
    }

    private Membership membershipOf(String number) {
        return readers.findByReaderNumber(number).orElseThrow().getMembership();
    }

    private void awaitStatus(String number, MembershipStatus expected) throws InterruptedException {
        for (int i = 0; i < 100 && membershipOf(number).getStatus() != expected; i++)
            Thread.sleep(100);
        assertEquals(expected, membershipOf(number).getStatus());
    }

    private JsonNode receive(String queue) throws IOException {
        final Message message = rabbitTemplate.receive(queue, 10_000);
        assertNotNull(message, "Nothing was sent to " + queue);
        return objectMapper.readTree(message.getBody());
    }

    private void answer(String exchange, String type, String closureId, String reason) throws IOException {
        rabbitTemplate.convertAndSend(exchange, type, objectMapper.writeValueAsString(
                objectMapper.createObjectNode().put("closureId", closureId).put("reason", reason)));
    }

    @TestConfiguration
    static class InMemoryBroker {
        @Bean
        ConnectionFactory connectionFactory() {
            final CachingConnectionFactory factory = new CachingConnectionFactory(MockConnectionFactoryFactory.build());
            factory.setPublisherConfirmType(CachingConnectionFactory.ConfirmType.SIMPLE);
            return factory;
        }
    }
}
