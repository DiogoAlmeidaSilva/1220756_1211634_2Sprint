package pt.psoft.g1.psoftg1.usermanagement.repositories;

import pt.psoft.g1.psoftg1.shared.services.Page;
import pt.psoft.g1.psoftg1.usermanagement.model.UserReadModel;
import pt.psoft.g1.psoftg1.usermanagement.services.SearchUsersQuery;

import java.util.List;
import java.util.Optional;

/**
 * CQRS - Repository of the read model.
 */
public interface UserReadRepository {

    <S extends UserReadModel> S save(S entity);

    boolean existsById(Long id);

    Optional<UserReadModel> findById(Long id);

    List<UserReadModel> findByUsernameAndIdNot(String username, Long id);

    void delete(UserReadModel user);

    List<UserReadModel> searchUsers(Page page, SearchUsersQuery query);
}
