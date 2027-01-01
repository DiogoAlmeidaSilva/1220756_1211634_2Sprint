package pt.psoft.g1.psoftg1.readermanagement.repositories;

import jakarta.persistence.EntityManager;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import lombok.RequiredArgsConstructor;
import org.springframework.util.StringUtils;
import pt.psoft.g1.psoftg1.readermanagement.model.Reader;
import pt.psoft.g1.psoftg1.readermanagement.services.SearchReadersQuery;
import pt.psoft.g1.psoftg1.shared.services.Page;

import java.util.ArrayList;
import java.util.List;

@RequiredArgsConstructor
public class ReaderSearchRepositoryImpl implements ReaderSearchRepository {
    private static final String READER_NUMBER = "readerNumber";

    private final EntityManager em;

    @Override
    public List<Reader> search(Page page, SearchReadersQuery query) {
        final CriteriaBuilder cb = em.getCriteriaBuilder();
        final CriteriaQuery<Reader> cq = cb.createQuery(Reader.class);
        final Root<Reader> reader = cq.from(Reader.class);
        final List<Predicate> where = new ArrayList<>();

        String orderBy = READER_NUMBER;
        if (StringUtils.hasText(query.getName())) {
            where.add(cb.like(reader.get("fullName"), "%" + query.getName() + "%"));
            orderBy = "fullName";
        }
        if (StringUtils.hasText(query.getEmail())) {
            where.add(cb.equal(reader.get("username"), query.getEmail()));
            orderBy = "username";
        }
        if (StringUtils.hasText(query.getPhoneNumber())) {
            where.add(cb.equal(reader.get("phoneNumber"), query.getPhoneNumber()));
            orderBy = "phoneNumber";
        }
        if (!where.isEmpty())
            cq.where(cb.or(where.toArray(new Predicate[0])));
        cq.orderBy(cb.asc(reader.get(orderBy)), cb.asc(reader.get(READER_NUMBER)));

        return em.createQuery(cq).setFirstResult((page.getNumber() - 1) * page.getLimit())
                .setMaxResults(page.getLimit()).getResultList();
    }
}
