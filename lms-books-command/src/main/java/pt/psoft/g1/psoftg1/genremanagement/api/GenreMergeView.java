package pt.psoft.g1.psoftg1.genremanagement.api;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Result of a merge of genres")
public record GenreMergeView(String redundantGenre, String targetGenre, int updatedBooks) {
}
