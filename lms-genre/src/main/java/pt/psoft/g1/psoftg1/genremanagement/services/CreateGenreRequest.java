package pt.psoft.g1.psoftg1.genremanagement.services;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "A DTO for creating a Genre")
public class CreateGenreRequest {
    @NotBlank
    @Size(min = 1, max = 100)
    private String genre;
}
