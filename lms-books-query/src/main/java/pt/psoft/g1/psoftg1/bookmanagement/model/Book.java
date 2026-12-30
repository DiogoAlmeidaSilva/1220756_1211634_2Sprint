package pt.psoft.g1.psoftg1.bookmanagement.model;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;
import pt.psoft.g1.psoftg1.replication.ChangeStamp;
import pt.psoft.g1.psoftg1.shared.model.Photo;

import java.util.List;

@Document("books")
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class Book {
    @Id
    private String isbn;
    @Indexed
    private String title;
    private String description;
    @Indexed
    private String genre;
    private List<BookAuthor> authors;
    private Photo photo;
    private ChangeStamp contentStamp;
    private ChangeStamp photoStamp;

    public Long getVersion() {
        return contentStamp.getVersion() + photoStamp.getVersion();
    }
}
