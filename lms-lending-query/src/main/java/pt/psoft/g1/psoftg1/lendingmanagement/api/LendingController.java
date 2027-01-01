package pt.psoft.g1.psoftg1.lendingmanagement.api;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import pt.psoft.g1.psoftg1.exceptions.NotFoundException;
import pt.psoft.g1.psoftg1.lendingmanagement.model.LendingReadModel;
import pt.psoft.g1.psoftg1.lendingmanagement.services.LendingQueryService;
import pt.psoft.g1.psoftg1.lendingmanagement.services.SearchLendingQuery;
import pt.psoft.g1.psoftg1.shared.api.ListResponse;
import pt.psoft.g1.psoftg1.shared.services.Page;
import pt.psoft.g1.psoftg1.shared.services.SearchRequest;
import pt.psoft.g1.psoftg1.usermanagement.services.AuthenticatedUserService;

import java.util.List;

/**
 * CQRS - Only the queries. The commands are in lms-lending-command.
 */
@Tag(name = "Lendings", description = "Endpoints for querying Lendings")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/lendings")
public class LendingController {
    private final LendingQueryService lendingQueryService;
    private final AuthenticatedUserService authenticatedUserService;
    private final LendingViewMapper lendingViewMapper;

    @Operation(summary = "Gets a specific Lending")
    @GetMapping(value = "/{year}/{seq}")
    public ResponseEntity<LendingView> findByLendingNumber(
            final Authentication authentication,
            @PathVariable("year")
                @Parameter(description = "The year of the Lending to find")
                final Integer year,
            @PathVariable("seq")
                @Parameter(description = "The sequencial of the Lending to find")
                final Long seq) {
        final LendingReadModel lending = lendingQueryService.getLending(year + "/" + seq);

        // a librarian sees every lending, a reader only their own
        if (!authenticatedUserService.isLibrarian(authentication)
                && !lending.getReader().getUsername().equals(authenticatedUserService.getUsername(authentication))) {
            throw new AccessDeniedException("Reader does not have permission to view this lending");
        }

        // the version is the one of the command side, where it is used in the If-Match of the return
        return ResponseEntity.ok().location(ServletUriComponentsBuilder.fromCurrentRequestUri().build().toUri())
                .contentType(MediaType.parseMediaType("application/hal+json"))
                .eTag(Long.toString(lending.getVersion()))
                .body(lendingViewMapper.toLendingView(lending));
    }

    @Operation(summary = "Get average lendings duration")
    @GetMapping(value = "/avgDuration")
    public LendingsAverageDurationView getAvgDuration() {
        return lendingViewMapper.toLendingsAverageDurationView(lendingQueryService.getAverageDuration());
    }

    @Operation(summary = "Get list of overdue lendings")
    @GetMapping(value = "/overdue")
    public ListResponse<LendingView> getOverdueLendings(@Valid @RequestBody final Page page) {
        final List<LendingReadModel> overdueLendings = lendingQueryService.getOverdue(page);
        if (overdueLendings.isEmpty()) {
            throw new NotFoundException("No lendings to show");
        }
        return new ListResponse<>(lendingViewMapper.toLendingView(overdueLendings));
    }

    // POST only because the filters go in the body: it does not change anything
    @Operation(summary = "Searches lendings")
    @PostMapping("/search")
    public ListResponse<LendingView> searchLendings(@RequestBody final SearchRequest<SearchLendingQuery> request) {
        return new ListResponse<>(lendingViewMapper.toLendingView(
                lendingQueryService.searchLendings(request.getPage(), request.getQuery())));
    }
}
