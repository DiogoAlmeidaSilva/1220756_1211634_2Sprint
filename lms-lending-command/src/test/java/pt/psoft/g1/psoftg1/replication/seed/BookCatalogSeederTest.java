package pt.psoft.g1.psoftg1.replication.seed;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.amqp.core.AmqpAdmin;
import org.springframework.amqp.core.QueueInformation;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import pt.psoft.g1.psoftg1.bookmanagement.api.BookViewAMQP;
import pt.psoft.g1.psoftg1.replication.LendingReplicationService;
import pt.psoft.g1.psoftg1.shared.model.BookEvents;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class BookCatalogSeederTest {
    private static final String NOT_READY = "{\"replicaId\":\"r1\",\"ready\":false,\"authors\":[],\"books\":[],\"last\":false}";

    private final RabbitTemplate rabbitTemplate = mock(RabbitTemplate.class);
    private final AmqpAdmin amqpAdmin = mock(AmqpAdmin.class);
    private final LendingReplicationService replicationService = mock(LendingReplicationService.class);
    private final BookCatalogSeeder seeder = new BookCatalogSeeder(rabbitTemplate, amqpAdmin, replicationService);

    @BeforeEach
    void setUp() {
        when(amqpAdmin.getQueueInfo(BookEvents.SEED_QUEUE))
                .thenReturn(new QueueInformation(BookEvents.SEED_QUEUE, 0, 1));
    }

    @Test
    void retriesWhenNotReadyAndUsesTheSameCopyIdInEveryRequest() throws Exception {
        when(rabbitTemplate.convertSendAndReceive(eq(""), eq(BookEvents.SEED_QUEUE), any(Object.class)))
                .thenReturn(NOT_READY, page("9782826012092", false), page("9789720706386", true));

        seeder.seed();
        seeder.seed(); // already copied, so nothing else is requested

        final ArgumentCaptor<Object> requests = ArgumentCaptor.forClass(Object.class);
        verify(rabbitTemplate, times(3)).convertSendAndReceive(eq(""), eq(BookEvents.SEED_QUEUE), requests.capture());
        final List<JsonNode> sent = requests.getAllValues().stream().map(BookCatalogSeederTest::read).toList();
        assertFalse(sent.get(0).path("copyId").asText().isBlank());
        assertEquals(1, sent.stream().map(request -> request.get("copyId")).distinct().count());
        assertEquals(List.of("", "", "9782826012092"),
                sent.stream().map(request -> request.get("after").asText()).toList());
        verify(replicationService, times(2)).apply(any(BookViewAMQP.class));
    }

    private static String page(String isbn, boolean last) {
        return "{\"replicaId\":\"r1\",\"ready\":true,\"authors\":[],\"books\":[{\"isbn\":\"" + isbn
                + "\",\"title\":\"Title\",\"version\":0}],\"last\":" + last + "}";
    }

    private static JsonNode read(Object json) {
        try {
            return new ObjectMapper().readTree(json.toString());
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
