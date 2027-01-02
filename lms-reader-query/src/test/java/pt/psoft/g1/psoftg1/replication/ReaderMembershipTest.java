package pt.psoft.g1.psoftg1.replication;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import pt.psoft.g1.psoftg1.readermanagement.api.MembershipAMQP;
import pt.psoft.g1.psoftg1.readermanagement.api.ReaderViewAMQP;
import pt.psoft.g1.psoftg1.readermanagement.model.Reader;
import pt.psoft.g1.psoftg1.readermanagement.repositories.ReaderRepository;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest(properties = { "spring.sql.init.mode=never", "spring.jpa.hibernate.ddl-auto=create-drop" })
@Import(ReaderReplicationService.class)
class ReaderMembershipTest {
    private static final String NUMBER = "2026/1";

    @Autowired
    private ReaderReplicationService replicationService;
    @Autowired
    private ReaderRepository readers;

    @Test
    void membershipAndOtherDataChangeIndependently() {
        assertTrue(replicationService.apply(event("Ana Silva", 0, null)));
        assertEquals("ACTIVE", reader().getMembershipStatus());
        assertEquals("0", reader().getETag());

        // the closure does not change the version of the other data
        assertTrue(replicationService.apply(event("Ana Silva", 0, membership("CLOSING", null, 1))));
        assertEquals("CLOSING", reader().getMembershipStatus());
        assertEquals("0.1", reader().getETag());

        // an edit made in a replica that did not know about the closure
        assertTrue(replicationService.apply(event("Ana Costa", 1, membership("ACTIVE", null, 0))));
        assertEquals("Ana Costa", reader().getFullName());
        assertEquals("CLOSING", reader().getMembershipStatus());

        assertTrue(replicationService.apply(event("Ana Silva", 0, membership("ACTIVE", "Active lendings", 2))));
        assertEquals("Ana Costa", reader().getFullName());
        assertEquals("ACTIVE", reader().getMembershipStatus());
        assertEquals("Active lendings", reader().getClosureRefusal());

        assertFalse(replicationService.apply(event("Ana Silva", 0, membership("CLOSING", null, 1))));
        assertFalse(replicationService.apply(event("Ana Costa", 1, null)));
    }

    private Reader reader() {
        return readers.findById(NUMBER).orElseThrow();
    }

    private static MembershipAMQP membership(String status, String refusal, long version) {
        return new MembershipAMQP(status, refusal, version, version, "r");
    }

    private static ReaderViewAMQP event(String name, long version, MembershipAMQP membership) {
        final ReaderViewAMQP event = new ReaderViewAMQP();
        event.setReaderNumber(NUMBER);
        event.setUsername("ana@mail.com");
        event.setFullName(name);
        event.setBirthDate("2000-01-01");
        event.setPhoneNumber("919191919");
        event.setInterestList(List.of());
        event.setVersion(version);
        event.setModifiedAt(version);
        event.setModifiedBy("r");
        event.setMembership(membership);
        return event;
    }
}
