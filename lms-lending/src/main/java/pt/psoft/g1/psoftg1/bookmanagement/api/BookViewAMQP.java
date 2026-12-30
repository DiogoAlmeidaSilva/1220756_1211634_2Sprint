package pt.psoft.g1.psoftg1.bookmanagement.api;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * The fields of the lms-books events used by this service.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class BookViewAMQP {
    private String isbn;
    private String title;
    private Long version;
    private Long modifiedAt;
    private String modifiedBy;
}
