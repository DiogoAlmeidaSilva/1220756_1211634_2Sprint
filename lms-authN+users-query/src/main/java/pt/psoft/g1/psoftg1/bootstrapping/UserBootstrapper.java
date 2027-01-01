package pt.psoft.g1.psoftg1.bootstrapping;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import pt.psoft.g1.psoftg1.usermanagement.model.UserReadModel;
import pt.psoft.g1.psoftg1.usermanagement.repositories.UserReadRepository;

import java.time.LocalDateTime;

/**
 * Same users, with the same ids, as the UserBootstrapper of lms-authN+users-command, which sends no events for them.
 */
@Component
@RequiredArgsConstructor
@Profile("bootstrap")
@Order(1)
public class UserBootstrapper implements CommandLineRunner {

    private final UserReadRepository userReadRepository;

    @Override
    public void run(final String... args) {
        create(1L, "manuel@gmail.com", "Manuel Sarapinto das Coives");
        create(2L, "maria@gmail.com", "Maria Roberta");
    }

    private void create(final Long id, final String username, final String fullName) {
        if (!userReadRepository.existsById(id)) {
            userReadRepository.save(new UserReadModel(id, username, fullName, true, LocalDateTime.now(), 0L, null, null));
        }
    }
}
