package pt.psoft.g1.psoftg1.usermanagement.services;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pt.psoft.g1.psoftg1.exceptions.NotFoundException;
import pt.psoft.g1.psoftg1.shared.services.Page;
import pt.psoft.g1.psoftg1.usermanagement.model.UserReadModel;
import pt.psoft.g1.psoftg1.usermanagement.repositories.UserReadRepository;

import java.util.List;

/**
 * CQRS - Query side. Only reads and never changes state.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserQueryService {

    private final UserReadRepository userReadRepo;

    public UserReadModel getUser(final Long id) {
        // throws 404 Not Found if the user does not exist or is not enabled
        return userReadRepo.findById(id).filter(UserReadModel::isEnabled)
                .orElseThrow(() -> new NotFoundException("Entity User with id " + id + " not found"));
    }

    public List<UserReadModel> searchUsers(Page page, SearchUsersQuery query) {
        if (page == null) {
            page = new Page(1, 10);
        }
        if (query == null) {
            query = new SearchUsersQuery("", "");
        }
        return userReadRepo.searchUsers(page, query);
    }
}
