package pt.psoft.g1.psoftg1.configuration;

import org.springframework.amqp.core.*;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import pt.psoft.g1.psoftg1.genremanagement.api.BookRabbitmqController;
import pt.psoft.g1.psoftg1.genremanagement.api.GenreRabbitmqController;
import pt.psoft.g1.psoftg1.genremanagement.services.BookGenreService;
import pt.psoft.g1.psoftg1.genremanagement.services.GenreService;
import pt.psoft.g1.psoftg1.shared.model.BookEvents;
import pt.psoft.g1.psoftg1.shared.model.GenreEvents;

@Profile("!test")
@Configuration
public class RabbitmqClientConfig {

    // Exchange owned by this microservice
    @Bean(name = "genresExchange")
    public DirectExchange genresExchange() {
        return new DirectExchange(GenreEvents.EXCHANGE);
    }

    // Exchange owned by lms-books (declared here too, so the bindings work regardless of start order)
    @Bean(name = "booksExchange")
    public DirectExchange booksExchange() {
        return new DirectExchange(BookEvents.EXCHANGE);
    }

    // ---- Genre events (sync between lms-genre instances) ----

    @Bean(name = "autoDeleteQueue_Genre_Created")
    public Queue autoDeleteQueue_Genre_Created() {
        return new AnonymousQueue();
    }

    @Bean
    public Binding bindingGenreCreated(@Qualifier("genresExchange") DirectExchange exchange,
                                       @Qualifier("autoDeleteQueue_Genre_Created") Queue queue) {
        return BindingBuilder.bind(queue).to(exchange).with(GenreEvents.GENRE_CREATED);
    }

    @Bean
    public GenreRabbitmqController genreReceiver(GenreService genreService) {
        return new GenreRabbitmqController(genreService);
    }

    // ---- Book events (published by lms-books) ----

    @Bean(name = "autoDeleteQueue_Book_Created")
    public Queue autoDeleteQueue_Book_Created() {
        return new AnonymousQueue();
    }

    @Bean(name = "autoDeleteQueue_Book_Updated")
    public Queue autoDeleteQueue_Book_Updated() {
        return new AnonymousQueue();
    }

    @Bean(name = "autoDeleteQueue_Book_Deleted")
    public Queue autoDeleteQueue_Book_Deleted() {
        return new AnonymousQueue();
    }

    @Bean
    public Binding bindingBookCreated(@Qualifier("booksExchange") DirectExchange exchange,
                                      @Qualifier("autoDeleteQueue_Book_Created") Queue queue) {
        return BindingBuilder.bind(queue).to(exchange).with(BookEvents.BOOK_CREATED);
    }

    @Bean
    public Binding bindingBookUpdated(@Qualifier("booksExchange") DirectExchange exchange,
                                      @Qualifier("autoDeleteQueue_Book_Updated") Queue queue) {
        return BindingBuilder.bind(queue).to(exchange).with(BookEvents.BOOK_UPDATED);
    }

    @Bean
    public Binding bindingBookDeleted(@Qualifier("booksExchange") DirectExchange exchange,
                                      @Qualifier("autoDeleteQueue_Book_Deleted") Queue queue) {
        return BindingBuilder.bind(queue).to(exchange).with(BookEvents.BOOK_DELETED);
    }

    @Bean
    public BookRabbitmqController bookReceiver(BookGenreService bookGenreService) {
        return new BookRabbitmqController(bookGenreService);
    }
}
