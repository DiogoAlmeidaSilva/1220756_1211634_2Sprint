package pt.psoft.g1.psoftg1.genremanagement.infrastructure.publishers.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;
import pt.psoft.g1.psoftg1.genremanagement.api.GenreViewAMQP;
import pt.psoft.g1.psoftg1.genremanagement.model.Genre;
import pt.psoft.g1.psoftg1.genremanagement.publishers.GenreEventsPublisher;
import pt.psoft.g1.psoftg1.shared.model.GenreEvents;

@Service
@RequiredArgsConstructor
public class GenreEventsRabbitmqPublisherImpl implements GenreEventsPublisher {

    private final RabbitTemplate template;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    public GenreViewAMQP sendGenreCreated(Genre genre) {
        return sendGenreEvent(genre, GenreEvents.GENRE_CREATED);
    }

    private GenreViewAMQP sendGenreEvent(Genre genre, String genreEventType) {
        System.out.println("Send Genre event to AMQP Broker: " + genre.getGenre());

        try {
            GenreViewAMQP genreViewAMQP = new GenreViewAMQP(genre.getGenre());
            String message = objectMapper.writeValueAsString(genreViewAMQP);

            template.convertAndSend(GenreEvents.EXCHANGE, genreEventType, message);

            return genreViewAMQP;
        } catch (Exception ex) {
            System.out.println(" [x] Exception sending genre event: '" + ex.getMessage() + "'");
            return null;
        }
    }
}
