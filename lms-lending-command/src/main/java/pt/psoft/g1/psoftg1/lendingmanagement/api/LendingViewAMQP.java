package pt.psoft.g1.psoftg1.lendingmanagement.api;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Dates use the ISO format (yyyy-MM-dd). The book title and the reader username are included so that a
 * lending can be stored before the events of its book and reader arrive.
 */
@Data
@NoArgsConstructor
@Schema(description = "A Lending for AMQP communication")
@JsonIgnoreProperties(ignoreUnknown = true)
public class LendingViewAMQP {
    private String lendingNumber;
    private String isbn;
    private String bookTitle;
    private String readerNumber;
    private String readerUsername;
    private String startDate;
    private String limitDate;
    private String returnedDate;
    private String status;
    private String bookCopyId;
    private String lostDate;
    private String commentary;
    private int fineValuePerDayInCents;
    private Long version;
    private Long modifiedAt;
    private String modifiedBy;
}
