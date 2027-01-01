package pt.psoft.g1.psoftg1.readermanagement.api;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.security.RolesAllowed;
import jakarta.validation.ValidationException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import pt.psoft.g1.psoftg1.exceptions.NotFoundException;
import pt.psoft.g1.psoftg1.external.service.ApiNinjasService;
import pt.psoft.g1.psoftg1.readermanagement.model.Reader;
import pt.psoft.g1.psoftg1.readermanagement.services.ReaderService;
import pt.psoft.g1.psoftg1.readermanagement.services.SearchReadersQuery;
import pt.psoft.g1.psoftg1.shared.api.ListResponse;
import pt.psoft.g1.psoftg1.shared.services.SearchRequest;
import pt.psoft.g1.psoftg1.usermanagement.model.AuthenticatedUser;
import pt.psoft.g1.psoftg1.usermanagement.model.Role;

import java.util.List;

@Tag(name = "Readers", description = "Endpoints to read the readers")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/readers")
class ReaderController {
    private final ReaderService readerService;
    private final ReaderViewMapper readerViewMapper;
    private final ApiNinjasService apiNinjasService;

    @Operation(summary = "Gets the reader data if authenticated as Reader or all readers if authenticated as Librarian")
    @GetMapping
    public ResponseEntity<?> getData(Authentication authentication) {
        final AuthenticatedUser loggedUser = AuthenticatedUser.from(authentication);
        if (loggedUser.librarian())
            return ResponseEntity.ok(readerViewMapper.toReaderView(readerService.findAll()));

        final Reader reader = findLoggedReader(loggedUser);
        return ResponseEntity.ok().eTag(Long.toString(reader.getVersion()))
                .body(readerViewMapper.toReaderView(reader));
    }

    @Operation(summary = "Gets reader by number")
    @GetMapping("/{year}/{seq}")
    public ResponseEntity<ReaderQuoteView> findByReaderNumber(@PathVariable("year") final Integer year,
            @PathVariable("seq") final Long seq) {
        final Reader reader = readerService.findByReaderNumber(year + "/" + seq)
                .orElseThrow(() -> new NotFoundException("Could not find reader from specified reader number"));
        final String quote = apiNinjasService.getRandomEventFromYearMonth(reader.getBirthDate().getYear(),
                reader.getBirthDate().getMonthValue());
        return ResponseEntity.ok().eTag(Long.toString(reader.getVersion()))
                .body(readerViewMapper.toReaderQuoteView(reader, quote));
    }

    @Operation(summary = "Gets a list of Readers by phoneNumber")
    @GetMapping(params = "phoneNumber")
    public ListResponse<ReaderView> findByPhoneNumber(@RequestParam("phoneNumber") final String phoneNumber) {
        final List<Reader> readers = readerService.findByPhoneNumber(phoneNumber);
        if (readers.isEmpty())
            throw readerNotFound(phoneNumber);
        return new ListResponse<>(readerViewMapper.toReaderView(readers));
    }

    @Operation(summary = "Gets a list of Readers by name")
    @RolesAllowed(Role.LIBRARIAN)
    @GetMapping(params = "name")
    public ListResponse<ReaderView> findByReaderName(@RequestParam("name") final String name) {
        final List<Reader> readers = readerService.findByName(name);
        if (readers.isEmpty())
            throw new NotFoundException("Could not find reader with name: " + name);
        return new ListResponse<>(readerViewMapper.toReaderView(readers));
    }

    @Operation(summary = "Gets a reader photo")
    @GetMapping("/{year}/{seq}/photo")
    public ResponseEntity<byte[]> getSpecificReaderPhoto(@PathVariable("year") final Integer year,
            @PathVariable("seq") final Long seq, Authentication authentication) {
        final AuthenticatedUser loggedUser = AuthenticatedUser.from(authentication);
        final String readerNumber = year + "/" + seq;
        if (!loggedUser.librarian() && !findLoggedReader(loggedUser).getReaderNumber().equals(readerNumber))
            throw new AccessDeniedException("Reader does not have permission to view another reader's photo");

        return photoOf(readerService.findByReaderNumber(readerNumber)
                .orElseThrow(() -> readerNotFound(loggedUser.username())));
    }

    @Operation(summary = "Gets the photo of the authenticated reader")
    @GetMapping("/photo")
    public ResponseEntity<byte[]> getReaderOwnPhoto(Authentication authentication) {
        final AuthenticatedUser loggedUser = AuthenticatedUser.from(authentication);
        return photoOf(readerService.findByUsername(loggedUser.username()).orElseThrow(
                () -> new AccessDeniedException("Could not find a valid reader from current auth")));
    }

    @Operation(summary = "Searches readers by name, email or phone number")
    @PostMapping("/search")
    public ListResponse<ReaderView> searchReaders(@RequestBody final SearchRequest<SearchReadersQuery> request) {
        return new ListResponse<>(
                readerViewMapper.toReaderView(readerService.search(request.getPage(), request.getQuery())));
    }

    private Reader findLoggedReader(AuthenticatedUser loggedUser) {
        return readerService.findByUsername(loggedUser.username())
                .orElseThrow(() -> readerNotFound(loggedUser.username()));
    }

    private ResponseEntity<byte[]> photoOf(Reader reader) {
        if (reader.getPhotoFile() == null)
            return ResponseEntity.notFound().build();

        final String extension = StringUtils.getFilenameExtension(reader.getPhotoFile());
        if (extension == null)
            throw new ValidationException("Unable to get file extension");
        final MediaType type = extension.equals("png") ? MediaType.IMAGE_PNG : MediaType.IMAGE_JPEG;
        return readerService.findPhoto(reader.getReaderNumber())
                .map(content -> ResponseEntity.ok().contentType(type).body(content))
                .orElseGet(() -> ResponseEntity.ok().build());
    }

    private static NotFoundException readerNotFound(String id) {
        return new NotFoundException("Entity ReaderDetails with id " + id + " not found");
    }
}
