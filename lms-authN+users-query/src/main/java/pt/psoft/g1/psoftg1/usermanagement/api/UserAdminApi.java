package pt.psoft.g1.psoftg1.usermanagement.api;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.security.RolesAllowed;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pt.psoft.g1.psoftg1.shared.api.ListResponse;
import pt.psoft.g1.psoftg1.shared.services.SearchRequest;
import pt.psoft.g1.psoftg1.usermanagement.model.Role;
import pt.psoft.g1.psoftg1.usermanagement.services.SearchUsersQuery;
import pt.psoft.g1.psoftg1.usermanagement.services.UserQueryService;

/**
 * CQRS - Only the queries. The commands are in lms-authN+users-command.
 */
@Tag(name = "UserAdmin")
@RestController
@RequestMapping(path = "api/admin/users")
@RolesAllowed(Role.ADMIN)
@RequiredArgsConstructor
public class UserAdminApi {

    private final UserQueryService userQueryService;
    private final UserViewMapper userViewMapper;

    @GetMapping("{id}")
    public UserView get(@PathVariable final Long id) {
        return userViewMapper.toUserView(userQueryService.getUser(id));
    }

    // POST only because the filters go in the body: it does not change anything
    @PostMapping("search")
    public ListResponse<UserView> search(@RequestBody final SearchRequest<SearchUsersQuery> request) {
        return new ListResponse<>(
                userViewMapper.toUserView(userQueryService.searchUsers(request.getPage(), request.getQuery())));
    }
}
