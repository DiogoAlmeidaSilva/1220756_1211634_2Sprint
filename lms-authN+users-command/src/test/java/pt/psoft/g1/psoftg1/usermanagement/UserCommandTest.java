package pt.psoft.g1.psoftg1.usermanagement;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import pt.psoft.g1.psoftg1.exceptions.ConflictException;
import pt.psoft.g1.psoftg1.usermanagement.model.Role;
import pt.psoft.g1.psoftg1.usermanagement.model.User;
import pt.psoft.g1.psoftg1.usermanagement.repositories.UserRepository;
import pt.psoft.g1.psoftg1.usermanagement.services.CreateUserCommand;
import pt.psoft.g1.psoftg1.usermanagement.services.UpdateUserCommand;
import pt.psoft.g1.psoftg1.usermanagement.services.UserCommandService;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:commanddb")
@AutoConfigureMockMvc
@ActiveProfiles("bootstrap")
@Transactional
class UserCommandTest {

    private static final String PASSWORD = "Test12345_";

    @Autowired
    private UserCommandService commands;
    @Autowired
    private UserRepository repository;
    @Autowired
    private MockMvc mockMvc;

    private User createAna() {
        return commands.create(new CreateUserCommand("ana@mail.com", PASSWORD, "Ana Silva", Role.READER));
    }

    @Test
    void partialUpdateKeepsTheOtherFields() {
        final Long id = createAna().getId();
        final String passwordBefore = repository.getById(id).getPassword();

        commands.update(new UpdateUserCommand(id, "Ana Costa", null, null, null));

        final User user = repository.getById(id);
        assertEquals("Ana Costa", user.getName().toString());
        assertEquals("ana@mail.com", user.getUsername());
        assertEquals(passwordBefore, user.getPassword());
    }

    @Test
    void invalidCommandsAreRejected() {
        createAna();
        assertThrows(ConflictException.class, this::createAna);
        assertThrows(IllegalArgumentException.class,
                () -> commands.create(new CreateUserCommand("rui@mail.com", PASSWORD, "Rui", null)));
    }

    @Test
    void bootstrappedUserCanLogin() throws Exception {
        mockMvc.perform(post("/api/public/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"maria@gmail.com\",\"password\":\"Mariaroberta!123\"}"))
                .andExpect(status().isOk()).andExpect(header().exists(HttpHeaders.AUTHORIZATION))
                .andExpect(jsonPath("$.id").value("2")).andExpect(jsonPath("$.fullName").value("Maria Roberta"));
    }

    @Test
    void registeredUserCanLogin() throws Exception {
        mockMvc.perform(post("/api/public/register").contentType(MediaType.APPLICATION_JSON).content(
                "{\"username\":\"rita@mail.com\",\"password\":\"Test12345_\",\"name\":\"Rita Sousa\",\"role\":\"READER\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.username").value("rita@mail.com"))
                .andExpect(jsonPath("$.fullName").value("Rita Sousa"));

        mockMvc.perform(post("/api/public/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"rita@mail.com\",\"password\":\"Test12345_\"}")).andExpect(status().isOk());
    }

    @Test
    @WithMockUser(roles = Role.ADMIN)
    void adminCanUpdateAndDeleteButNotQuery() throws Exception {
        final Long id = createAna().getId();

        mockMvc.perform(put("/api/admin/users/" + id).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Ana Costa\"}")).andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Ana Costa"));
        mockMvc.perform(delete("/api/admin/users/" + id)).andExpect(status().isOk());
        assertFalse(repository.findById(id).orElseThrow().isEnabled());

        // queries belong to lms-authN+users-query
        mockMvc.perform(get("/api/admin/users/" + id)).andExpect(status().isMethodNotAllowed());
    }
}
