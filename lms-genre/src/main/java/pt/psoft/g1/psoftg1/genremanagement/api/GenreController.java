package pt.psoft.g1.psoftg1.genremanagement.api;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import pt.psoft.g1.psoftg1.exceptions.NotFoundException;
import pt.psoft.g1.psoftg1.genremanagement.model.Genre;
import pt.psoft.g1.psoftg1.genremanagement.services.CreateGenreRequest;
import pt.psoft.g1.psoftg1.genremanagement.services.GenreBookCountDTO;
import pt.psoft.g1.psoftg1.genremanagement.services.GenreService;
import pt.psoft.g1.psoftg1.shared.api.ListResponse;

import java.net.URI;
import java.util.List;

@Tag(name = "Genres", description = "Endpoints for managing Genres")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/genres")
public class GenreController {

    private final GenreService genreService;
    private final GenreViewMapper genreViewMapper;

    @Operation(summary = "Gets all genres")
    @GetMapping
    public ListResponse<GenreView> findAll() {
        return new ListResponse<>(genreViewMapper.toGenreView(genreService.findAll()));
    }

    @Operation(summary = "Gets the top 5 genres by number of books")
    @GetMapping("/top5")
    public ListResponse<GenreBookCountView> getTop5() {
        final List<GenreBookCountDTO> top = genreService.findTopGenreByBooks();
        if (top.isEmpty())
            throw new NotFoundException("No genres to show");
        return new ListResponse<>(genreViewMapper.toGenreBookCountView(top));
    }

    @Operation(summary = "Gets a specific genre by its name")
    @GetMapping("/{genre}")
    public ResponseEntity<GenreView> findByName(@PathVariable("genre") final String genre) {
        final Genre g = genreService.findByString(genre)
                .orElseThrow(() -> new NotFoundException(Genre.class, genre));
        return ResponseEntity.ok(genreViewMapper.toGenreView(g));
    }

    @Operation(summary = "Creates a new genre")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ResponseEntity<GenreView> create(@Valid @RequestBody final CreateGenreRequest request) {
        final Genre genre = genreService.create(request);
        final URI location = ServletUriComponentsBuilder.fromCurrentRequestUri()
                .pathSegment(genre.getGenre()).build().encode().toUri();
        return ResponseEntity.created(location).body(genreViewMapper.toGenreView(genre));
    }
}
