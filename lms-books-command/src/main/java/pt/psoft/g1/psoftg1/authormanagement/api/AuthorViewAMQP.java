package pt.psoft.g1.psoftg1.authormanagement.api;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.NoArgsConstructor;
import pt.psoft.g1.psoftg1.replication.ChangeStamp;
import pt.psoft.g1.psoftg1.replication.PhotoAMQP;

@Data
@NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@Schema(description = "An Author for AMQP communication")
public class AuthorViewAMQP {
    private Long authorNumber;
    private String name;
    private String bio;
    private PhotoAMQP photo;

    private ChangeStamp photoStamp = ChangeStamp.initial();
    private Long version;
    private Long modifiedAt;
    private String modifiedBy;

    public ChangeStamp contentStamp() {
        return new ChangeStamp(version - photoStamp.getVersion(), modifiedAt, modifiedBy);
    }
}
