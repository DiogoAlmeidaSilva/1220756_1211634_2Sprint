package pt.psoft.g1.psoftg1.authormanagement.repositories;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Repository;
import pt.psoft.g1.psoftg1.authormanagement.model.Author;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

@Repository
@RequiredArgsConstructor
public class AuthorRepository {
    private final MongoTemplate mongoTemplate;

    public Optional<Author> findByAuthorNumber(Long authorNumber) {
        return Optional.ofNullable(mongoTemplate.findById(authorNumber, Author.class));
    }

    public List<Author> findByNameStartingWith(String name) {
        return findWithoutPhotoContent(Criteria.where("name").regex("^" + Pattern.quote(name)));
    }

    public List<Author> findAll(Collection<Long> authorNumbers) {
        return findWithoutPhotoContent(Criteria.where("_id").in(authorNumbers));
    }

    public void save(Author author) {
        mongoTemplate.save(author);
    }

    private List<Author> findWithoutPhotoContent(Criteria criteria) {
        final Query query = Query.query(criteria).with(Sort.by("_id"));
        query.fields().exclude("photo.content");
        return mongoTemplate.find(query, Author.class);
    }
}
