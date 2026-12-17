package pt.psoft.g1.psoftg1.genremanagement.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import pt.psoft.g1.psoftg1.genremanagement.services.BookGenreService;

import java.nio.charset.StandardCharsets;

/**
 * Receives BOOK_* events published by lms-books to keep the local
 * books-per-genre projection up to date (used by /api/genres/top5).
 * Registered as a bean in RabbitmqClientConfig (not active in the "test" profile).
 */
@RequiredArgsConstructor
public class BookRabbitmqController {

    private final BookGenreService bookGenreService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @RabbitListener(queues = "#{autoDeleteQueue_Book_Created.name}")
    public void receiveBookCreatedMsg(Message msg) {
        final BookViewAMQP book = read(msg, "Created");
        if (book != null) bookGenreService.onBookCreated(book);
    }

    @RabbitListener(queues = "#{autoDeleteQueue_Book_Updated.name}")
    public void receiveBookUpdatedMsg(Message msg) {
        final BookViewAMQP book = read(msg, "Updated");
        if (book != null) bookGenreService.onBookUpdated(book);
    }

    @RabbitListener(queues = "#{autoDeleteQueue_Book_Deleted.name}")
    public void receiveBookDeletedMsg(Message msg) {
        final BookViewAMQP book = read(msg, "Deleted");
        if (book != null) bookGenreService.onBookDeleted(book);
    }

    private BookViewAMQP read(Message msg, String type) {
        try {
            String jsonReceived = new String(msg.getBody(), StandardCharsets.UTF_8);
            System.out.println(" [x] Received Book " + type + " by AMQP: " + jsonReceived + ".");
            return objectMapper.readValue(jsonReceived, BookViewAMQP.class);
        } catch (Exception ex) {
            System.out.println(" [x] Exception receiving book event from AMQP: '" + ex.getMessage() + "'");
            return null;
        }
    }
}
