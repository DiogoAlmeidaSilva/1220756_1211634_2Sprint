package pt.psoft.g1.psoftg1.genremanagement.api;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Subset of the book message published by lms-books.
 * Only the fields relevant to lms-genre are mapped; the rest are ignored.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@Schema(description = "A Book received from lms-books via AMQP")
public class BookViewAMQP {
    private String isbn;
    private String genre;
    private Long version;
}
