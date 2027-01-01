package pt.psoft.g1.psoftg1.lendingmanagement.infrastructure;

import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import lombok.RequiredArgsConstructor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.CrudRepository;
import org.springframework.data.repository.query.Param;
import org.springframework.util.StringUtils;
import pt.psoft.g1.psoftg1.lendingmanagement.model.LendingReadModel;
import pt.psoft.g1.psoftg1.lendingmanagement.model.LendingStatus;
import pt.psoft.g1.psoftg1.lendingmanagement.repositories.LendingReadRepository;
import pt.psoft.g1.psoftg1.shared.services.Page;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public interface SpringDataLendingReadRepository
        extends LendingReadRepository, LendingReadRepoCustom, CrudRepository<LendingReadModel, String> {

    @Override
    @Query("SELECT AVG((l.returnedDate - l.startDate) BY DAY) " +
            "FROM LendingReadModel l " +
            "WHERE l.returnedDate IS NOT NULL")
    Double getAverageDuration();

    @Override
    @Query("SELECT AVG((l.returnedDate - l.startDate) BY DAY) " +
            "FROM LendingReadModel l " +
            "WHERE l.returnedDate IS NOT NULL AND l.book.isbn = :isbn")
    Double getAvgLendingDurationByIsbn(@Param("isbn") String isbn);
}

/**
 * Custom interface to add custom methods to spring repository.
 */
interface LendingReadRepoCustom {

    List<LendingReadModel> getOverdue(Page page);

    List<LendingReadModel> searchLendings(Page page, String readerNumber, String isbn, Boolean returned,
            LocalDate startDate, LocalDate endDate);
}

/**
 * use JPA Criteria API to build the custom queries
 */
@RequiredArgsConstructor
class LendingReadRepoCustomImpl implements LendingReadRepoCustom {

    private final EntityManager em;

    @Override
    public List<LendingReadModel> getOverdue(final Page page) {
        final CriteriaBuilder cb = em.getCriteriaBuilder();
        final CriteriaQuery<LendingReadModel> cq = cb.createQuery(LendingReadModel.class);
        final Root<LendingReadModel> root = cq.from(LendingReadModel.class);

        cq.select(root).where(cb.equal(root.get("status"), LendingStatus.ACTIVE), cb.lessThan(root.get("limitDate"), LocalDate.now()));
        cq.orderBy(cb.asc(root.get("limitDate"))); // Order by limitDate, oldest first

        return getPage(cq, page);
    }

    @Override
    public List<LendingReadModel> searchLendings(final Page page, final String readerNumber, final String isbn,
            final Boolean returned, final LocalDate startDate, final LocalDate endDate) {
        final CriteriaBuilder cb = em.getCriteriaBuilder();
        final CriteriaQuery<LendingReadModel> cq = cb.createQuery(LendingReadModel.class);
        final Root<LendingReadModel> root = cq.from(LendingReadModel.class);

        final List<Predicate> where = new ArrayList<>();
        if (StringUtils.hasText(readerNumber)) {
            where.add(cb.like(root.get("reader").get("readerNumber"), readerNumber));
        }
        if (StringUtils.hasText(isbn)) {
            where.add(cb.like(root.get("book").get("isbn"), isbn));
        }
        if (returned != null) {
            where.add(cb.equal(root.get("status"), returned ? LendingStatus.RETURNED : LendingStatus.ACTIVE));
        }
        if (startDate != null) {
            where.add(cb.greaterThanOrEqualTo(root.get("startDate"), startDate));
        }
        if (endDate != null) {
            where.add(cb.lessThanOrEqualTo(root.get("startDate"), endDate));
        }

        cq.select(root).where(where.toArray(new Predicate[0]));
        cq.orderBy(cb.asc(root.get("lendingNumber")));

        return getPage(cq, page);
    }

    private List<LendingReadModel> getPage(final CriteriaQuery<LendingReadModel> cq, final Page page) {
        final TypedQuery<LendingReadModel> q = em.createQuery(cq);
        q.setFirstResult((page.getNumber() - 1) * page.getLimit());
        q.setMaxResults(page.getLimit());
        return q.getResultList();
    }
}
