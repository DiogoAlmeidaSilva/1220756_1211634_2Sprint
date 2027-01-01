package pt.psoft.g1.psoftg1.bookmanagement.repositories;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Collation;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Repository;
import org.springframework.util.StringUtils;
import pt.psoft.g1.psoftg1.bookmanagement.model.Book;
import pt.psoft.g1.psoftg1.bookmanagement.services.SearchBooksQuery;
import pt.psoft.g1.psoftg1.shared.repositories.LikePattern;
import pt.psoft.g1.psoftg1.shared.services.Page;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class BookRepository {
    private static final String TITLE = "title";
    private static final String GENRE = "genre";
    private static final String AUTHOR_NUMBER = "authors.authorNumber";
    private static final String AUTHOR_NAME = "authors.name";

    private final MongoTemplate mongoTemplate;

    public Optional<Book> findByIsbn(String isbn) {
        return Optional.ofNullable(mongoTemplate.findById(isbn, Book.class));
    }

    public List<Book> findByTitleOrGenreOrAuthorName(String title, String genre, String authorName) {
        final List<Criteria> criteria = new ArrayList<>();
        if (title != null)
            criteria.add(Criteria.where(TITLE).regex(LikePattern.contains(title)));
        if (genre != null)
            criteria.add(Criteria.where(GENRE).regex(LikePattern.contains(genre)));
        if (authorName != null)
            criteria.add(Criteria.where(AUTHOR_NAME).regex(LikePattern.startsWith(authorName)));
        if (criteria.isEmpty())
            return List.of();
        return findWithoutPhotos(Query.query(new Criteria().orOperator(criteria)));
    }

    public List<Book> findByAuthorNumber(Long authorNumber) {
        return findWithoutPhotos(Query.query(Criteria.where(AUTHOR_NUMBER).is(authorNumber)));
    }

    public List<Book> search(Page page, SearchBooksQuery filter) {
        final int first = (page.getNumber() - 1) * page.getLimit();
        if (first < 0)
            throw new IllegalArgumentException("first-result value cannot be negative : " + first);
        if (page.getLimit() < 0)
            throw new IllegalArgumentException("max-results cannot be negative");
        if (page.getLimit() == 0)
            return List.of();

        final Query query = new Query();
        if (StringUtils.hasText(filter.getTitle()))
            query.addCriteria(Criteria.where(TITLE).regex(LikePattern.startsWith(filter.getTitle())));
        if (StringUtils.hasText(filter.getGenre()))
            query.addCriteria(Criteria.where(GENRE).regex(LikePattern.startsWith(filter.getGenre())));
        if (StringUtils.hasText(filter.getAuthorName()))
            query.addCriteria(Criteria.where(AUTHOR_NAME).regex(LikePattern.startsWith(filter.getAuthorName())));

        query.with(Sort.by(TITLE, "_id")).collation(Collation.of("en"));
        query.skip(first).limit(page.getLimit());
        return findWithoutPhotos(query);
    }

    public void save(Book book) {
        mongoTemplate.save(book);
    }

    public void renameAuthor(Long authorNumber, String name) {
        mongoTemplate.updateMulti(Query.query(Criteria.where(AUTHOR_NUMBER).is(authorNumber)),
                new Update().set("authors.$[author].name", name)
                        .filterArray(Criteria.where("author.authorNumber").is(authorNumber)),
                Book.class);
    }

    private List<Book> findWithoutPhotos(Query query) {
        query.fields().exclude("photo");
        return mongoTemplate.find(query, Book.class);
    }
}
