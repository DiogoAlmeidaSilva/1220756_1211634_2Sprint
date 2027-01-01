package pt.psoft.g1.psoftg1.replication;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

@Document("replica")
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class Replica {
    static final int SINGLE_DOCUMENT = 1;

    @Id
    private Integer id;
    private String uuid;
    private boolean initialized;
}
