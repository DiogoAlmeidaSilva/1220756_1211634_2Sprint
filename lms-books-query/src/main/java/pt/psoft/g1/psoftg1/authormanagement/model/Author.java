package pt.psoft.g1.psoftg1.authormanagement.model;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;
import pt.psoft.g1.psoftg1.replication.ChangeStamp;
import pt.psoft.g1.psoftg1.shared.model.Photo;

@Document("authors")
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class Author {
    @Id
    private Long authorNumber;
    @Indexed
    private String name;
    private String bio;
    private Photo photo;
    private ChangeStamp contentStamp;
    private ChangeStamp photoStamp;

    public Long getVersion() {
        return contentStamp.getVersion() + photoStamp.getVersion();
    }
}
