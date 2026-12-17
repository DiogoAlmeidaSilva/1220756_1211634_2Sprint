package pt.psoft.g1.psoftg1.genremanagement.services;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class GenreBookCountDTO {
    private String genre;
    private long bookCount;
}
