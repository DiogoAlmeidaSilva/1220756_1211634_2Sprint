package pt.psoft.g1.psoftg1.genremanagement;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.dao.DataIntegrityViolationException;
import pt.psoft.g1.psoftg1.genremanagement.api.GenreMergeListener;
import pt.psoft.g1.psoftg1.genremanagement.services.GenreMergeService;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

class GenreMergeListenerTest {
    private final GenreMergeService service = mock(GenreMergeService.class);
    private final GenreMergeListener listener = new GenreMergeListener(service);

    @Test
    void mergeThatCannotBeStoredIsOnlyTriedTwice() {
        doThrow(new DataIntegrityViolationException("duplicate genre")).when(service).applyAndPublish(any());

        assertThrows(AmqpRejectAndDontRequeueException.class, () -> listener.receive(merge(false)));
        verify(service, times(2)).applyAndPublish(any());
    }

    @Test
    void mergeIsTriedAgainEvenIfItWasAlreadyRedelivered() {
        // RabbitMQ also marks as redelivered the messages returned by other failures, such as a lost connection
        doThrow(new DataIntegrityViolationException("duplicate genre")).doNothing().when(service)
                .applyAndPublish(any());

        assertDoesNotThrow(() -> listener.receive(merge(true)));
        verify(service, times(2)).applyAndPublish(any());
    }

    private static Message merge(boolean redelivered) {
        final MessageProperties properties = new MessageProperties();
        properties.setRedelivered(redelivered);
        return new Message("{\"redundantGenre\":\"A\",\"targetGenre\":\"B\",\"mergedAt\":1,\"mergedBy\":\"replica\"}"
                .getBytes(StandardCharsets.UTF_8), properties);
    }
}
