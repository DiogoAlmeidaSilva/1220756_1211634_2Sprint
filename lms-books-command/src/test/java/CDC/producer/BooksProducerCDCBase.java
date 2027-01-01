package CDC.producer;

import au.com.dius.pact.core.model.Interaction;
import au.com.dius.pact.core.model.Pact;
import au.com.dius.pact.provider.MessageAndMetadata;
import au.com.dius.pact.provider.junit5.MessageTestTarget;
import au.com.dius.pact.provider.junit5.PactVerificationContext;
import au.com.dius.pact.provider.junit5.PactVerificationInvocationContextProvider;
import com.fasterxml.jackson.core.JsonProcessingException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.TestTemplate;
import org.junit.jupiter.api.extension.ExtendWith;
import pt.psoft.g1.psoftg1.outbox.Outbox;
import pt.psoft.g1.psoftg1.authormanagement.api.AuthorViewAMQPMapperImpl;
import pt.psoft.g1.psoftg1.replication.CatalogEventFactory;
import pt.psoft.g1.psoftg1.replication.ChangeStamp;
import pt.psoft.g1.psoftg1.replication.PhotoTransfer;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.messaging.Message;

import java.util.ArrayList;
import java.util.HashMap;

import pt.psoft.g1.psoftg1.TestConfig;
import pt.psoft.g1.psoftg1.authormanagement.model.Author;
import pt.psoft.g1.psoftg1.bookmanagement.api.BookViewAMQPMapperImpl;
import pt.psoft.g1.psoftg1.bookmanagement.infrastructure.publishers.impl.BookEventsOutboxPublisherImpl;
import pt.psoft.g1.psoftg1.bookmanagement.publishers.BookEventsPublisher;
import pt.psoft.g1.psoftg1.bookmanagement.services.BookService;
import pt.psoft.g1.psoftg1.bookmanagement.api.BookViewAMQP;
import pt.psoft.g1.psoftg1.bookmanagement.model.Book;
import pt.psoft.g1.psoftg1.bookmanagement.model.BookCopy;
import pt.psoft.g1.psoftg1.bookmanagement.repositories.BookCopyRepository;
import pt.psoft.g1.psoftg1.genremanagement.model.Genre;

import java.util.List;

import static org.mockito.Mockito.when;

@Import(TestConfig.class)
@SpringBootTest(
         webEnvironment = SpringBootTest.WebEnvironment.NONE
        ,classes = {BookEventsOutboxPublisherImpl.class, BookService.class, BookViewAMQPMapperImpl.class,
                AuthorViewAMQPMapperImpl.class, CatalogEventFactory.class}
        , properties = {
                "stubrunner.amqp.mockConnection=true",
                "spring.profiles.active=test"
        }
)
public abstract class BooksProducerCDCBase {
    @Autowired
    BookEventsPublisher bookEventsPublisher;

    @Autowired
    BookViewAMQPMapperImpl bookViewAMQPMapper;

    @MockBean
    PhotoTransfer photoTransfer;

    @MockBean
    Outbox outbox;

    @MockBean
    BookCopyRepository bookCopyRepository;

    @TestTemplate
    @ExtendWith(PactVerificationInvocationContextProvider.class)
    void testTemplate(Pact pact, Interaction interaction, PactVerificationContext context) {
        context.verifyInteraction();
    }

    @BeforeEach
    void before(PactVerificationContext context) {
        context.setTarget(new MessageTestTarget(List.of(getClass().getPackageName())));
        when(bookCopyRepository.findByIsbn("6475803429671")).thenReturn(List.of(new BookCopy("6475803429671")));
    }

    protected MessageAndMetadata createdEvent() throws JsonProcessingException {

        Genre genre = new Genre("Infantil");

        Author author = new Author("José Saramago", "shot bio", "");
        List<Author> authors = new ArrayList<>();
        authors.add(author);

        Book book = new Book(
                "6475803429671",
                "title",
            "description",
                    genre,
                    authors,
        "");

        BookViewAMQP bookViewAMQP = bookEventsPublisher.sendBookCreated(saved(book, 0L));

        Message<String> message = new BookMessageBuilder().withBook(bookViewAMQP).build();

        return generateMessageAndMetadata(message);
    }

    protected MessageAndMetadata updatedEvent() throws JsonProcessingException {

        Genre genre = new Genre("Infantil");

        Author author = new Author("José Saramago", "shot bio", "");
        List<Author> authors = new ArrayList<>();
        authors.add(author);

        Book book = new Book(
                "6475803429671",
                "title",
                "description",
                genre,
                authors,
                "");

        BookViewAMQP bookViewAMQP = bookEventsPublisher.sendBookUpdated(saved(book, 1L));

        Message<String> message = new BookMessageBuilder().withBook(bookViewAMQP).build();

        return generateMessageAndMetadata(message);
    }

    private Book saved(Book book, Long version) {
        book.markCreated(new ChangeStamp(version, 1767000000000L, "replica"),
                new ChangeStamp(0L, 1767000000000L, "replica"));
        return book;
    }

    private MessageAndMetadata generateMessageAndMetadata(Message<String> message) {
        HashMap<String, Object> metadata = new HashMap<String, Object>();
        message.getHeaders().forEach((k, v) -> metadata.put(k, v));

        return new MessageAndMetadata(message.getPayload().getBytes(), metadata);
    }
}
