package pt.psoft.g1.psoftg1.genremanagement.api;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pt.psoft.g1.psoftg1.genremanagement.services.GenreMergeService;
import pt.psoft.g1.psoftg1.genremanagement.services.MergeGenresRequest;

@Tag(name = "Genres", description = "Endpoints for managing Genres")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/genres")
public class GenreController {
    private final GenreMergeService genreMergeService;

    @Operation(summary = "Merges a redundant genre into another one",
            description = "The books are changed by this request and the interests of the readers shortly after.")
    @PostMapping("/merge")
    public GenreMergeView merge(@Valid @RequestBody MergeGenresRequest request) {
        final int updatedBooks = genreMergeService.merge(request.redundantGenre(), request.targetGenre());
        return new GenreMergeView(request.redundantGenre(), request.targetGenre(), updatedBooks);
    }
}
