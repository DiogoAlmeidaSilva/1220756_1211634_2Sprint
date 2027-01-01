package pt.psoft.g1.psoftg1.usermanagement.infrastructure;

import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import lombok.RequiredArgsConstructor;
import org.springframework.data.repository.CrudRepository;
import org.springframework.util.StringUtils;
import pt.psoft.g1.psoftg1.shared.services.Page;
import pt.psoft.g1.psoftg1.usermanagement.model.UserReadModel;
import pt.psoft.g1.psoftg1.usermanagement.repositories.UserReadRepository;
import pt.psoft.g1.psoftg1.usermanagement.services.SearchUsersQuery;

import java.util.ArrayList;
import java.util.List;

public interface SpringDataUserReadRepository
        extends UserReadRepository, UserReadRepoCustom, CrudRepository<UserReadModel, Long> {
}

/**
 * Custom interface to add custom methods to spring repository.
 */
interface UserReadRepoCustom {

    List<UserReadModel> searchUsers(Page page, SearchUsersQuery query);
}

/**
 * use JPA Criteria API to build the custom query
 */
@RequiredArgsConstructor
class UserReadRepoCustomImpl implements UserReadRepoCustom {

    private final EntityManager em;

    @Override
    public List<UserReadModel> searchUsers(final Page page, final SearchUsersQuery query) {

        final CriteriaBuilder cb = em.getCriteriaBuilder();
        final CriteriaQuery<UserReadModel> cq = cb.createQuery(UserReadModel.class);
        final Root<UserReadModel> root = cq.from(UserReadModel.class);
        cq.select(root);

        final List<Predicate> where = new ArrayList<>();
        if (StringUtils.hasText(query.getUsername())) {
            where.add(cb.equal(root.get("username"), query.getUsername()));
        }
        if (StringUtils.hasText(query.getFullName())) {
            where.add(cb.like(root.get("fullName"), "%" + query.getFullName() + "%"));
        }

        // search using OR
        if (!where.isEmpty()) {
            cq.where(cb.or(where.toArray(new Predicate[0])));
        }

        cq.orderBy(cb.desc(root.get("createdAt")));

        final TypedQuery<UserReadModel> q = em.createQuery(cq);
        q.setFirstResult((page.getNumber() - 1) * page.getLimit());
        q.setMaxResults(page.getLimit());

        return q.getResultList();
    }
}
