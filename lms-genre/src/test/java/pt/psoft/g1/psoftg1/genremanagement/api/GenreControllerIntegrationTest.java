package pt.psoft.g1.psoftg1.genremanagement.api;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import pt.psoft.g1.psoftg1.genremanagement.model.Genre;
import pt.psoft.g1.psoftg1.genremanagement.publishers.GenreEventsPublisher;
import pt.psoft.g1.psoftg1.genremanagement.services.BookGenreService;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class GenreControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private BookGenreService bookGenreService;

    @MockBean
    private GenreEventsPublisher genreEventsPublisher;

    @Test
    void unauthenticatedRequestIsRejected() throws Exception {
        mockMvc.perform(get("/api/genres")).andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(roles = "READER")
    void listsBootstrappedGenres() throws Exception {
        mockMvc.perform(get("/api/genres"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(5));
    }

    @Test
    @WithMockUser(roles = "READER")
    void getsGenreByName() throws Exception {
        mockMvc.perform(get("/api/genres/Romance"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.genre").value("Romance"));
    }

    @Test
    @WithMockUser(roles = "READER")
    void unknownGenreReturns404() throws Exception {
        mockMvc.perform(get("/api/genres/Inexistente")).andExpect(status().isNotFound());
    }

    @Test
    @WithMockUser(roles = "READER")
    void readerCannotCreateGenre() throws Exception {
        mockMvc.perform(post("/api/genres").contentType(MediaType.APPLICATION_JSON)
                .content("{\"genre\":\"Policial\"}")).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "LIBRARIAN")
    void librarianCreatesGenreAndEventIsPublished() throws Exception {
        mockMvc.perform(post("/api/genres").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"genre\":\"Poesia\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.genre").value("Poesia"));
        verify(genreEventsPublisher).sendGenreCreated(any(Genre.class));

        mockMvc.perform(post("/api/genres").contentType(MediaType.APPLICATION_JSON)
                .content("{\"genre\":\"Poesia\"}")).andExpect(status().isConflict());
    }

    @Test
    @WithMockUser(roles = "LIBRARIAN")
    void top5CountsBooksReceivedFromBookEvents() throws Exception {
        bookGenreService.onBookCreated(new BookViewAMQP("9789720706386", "Fantasia", 1L));
        bookGenreService.onBookCreated(new BookViewAMQP("9789723716160", "Fantasia", 1L));
        bookGenreService.onBookCreated(new BookViewAMQP("9789895612864", "Thriller", 1L));

        mockMvc.perform(get("/api/genres/top5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].genreView.genre").value("Fantasia"))
                .andExpect(jsonPath("$.items[0].bookCount").value(2));
    }
}
