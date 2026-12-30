package pt.psoft.g1.psoftg1.bookmanagement.model;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.mongodb.core.index.Indexed;

@Getter
@NoArgsConstructor
@AllArgsConstructor
public class BookAuthor {
    @Indexed
    private Long authorNumber;
    @Indexed
    private String name;
}
