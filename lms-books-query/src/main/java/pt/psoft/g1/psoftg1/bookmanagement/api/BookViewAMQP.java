package pt.psoft.g1.psoftg1.bookmanagement.api;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.NoArgsConstructor;
import pt.psoft.g1.psoftg1.replication.ChangeStamp;
import pt.psoft.g1.psoftg1.replication.PhotoAMQP;

import java.util.List;

@Data
@NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@Schema(description = "A Book for AMQP communication")
public class BookViewAMQP {
    private String isbn;
    private String title;
    private String description;
    private List<Long> authorIds;
    private String genre;
    private PhotoAMQP photo;

    private ChangeStamp photoStamp = ChangeStamp.initial();
    private Long version;
    private Long modifiedAt;
    private String modifiedBy;

    public ChangeStamp contentStamp() {
        return new ChangeStamp(version - photoStamp.getVersion(), modifiedAt, modifiedBy);
    }
}
