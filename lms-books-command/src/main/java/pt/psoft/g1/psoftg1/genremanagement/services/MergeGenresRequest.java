package pt.psoft.g1.psoftg1.genremanagement.services;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

@Schema(description = "Genre to be replaced by another existing genre")
public record MergeGenresRequest(@NotBlank String redundantGenre, @NotBlank String targetGenre) {
}
