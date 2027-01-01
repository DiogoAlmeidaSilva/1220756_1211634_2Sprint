package pt.psoft.g1.psoftg1.replication.seed;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pt.psoft.g1.psoftg1.authormanagement.api.AuthorViewAMQP;
import pt.psoft.g1.psoftg1.authormanagement.repositories.AuthorRepository;
import pt.psoft.g1.psoftg1.bookmanagement.api.BookViewAMQP;
import pt.psoft.g1.psoftg1.bookmanagement.model.Book;
import pt.psoft.g1.psoftg1.bookmanagement.repositories.BookRepository;
import pt.psoft.g1.psoftg1.genremanagement.api.GenreMergedAMQP;
import pt.psoft.g1.psoftg1.genremanagement.repositories.GenreRepository;
import pt.psoft.g1.psoftg1.replication.CatalogEventFactory;
import pt.psoft.g1.psoftg1.replication.ReplicaIdentity;

import java.util.List;

@Service
@RequiredArgsConstructor
public class SeedPageReader {
    static final int PAGE_SIZE = 50;

    private final AuthorRepository authorRepository;
    private final BookRepository bookRepository;
    private final GenreRepository genreRepository;
    private final CatalogEventFactory eventFactory;
    private final ReplicaIdentity replica;

    public SeedPage notReady() {
        return new SeedPage(replica.getId(), false, List.of(), List.of(), List.of(), false);
    }

    @Transactional(readOnly = true)
    public SeedPage read(SeedRequest request) {
        final Pageable limit = PageRequest.of(0, PAGE_SIZE);
        return switch (request.kind()) {
            case AUTHORS -> {
                final List<AuthorViewAMQP> authors = authorRepository
                        .findAllAfter(Long.valueOf(request.after()), limit).stream().map(eventFactory::toEvent).toList();
                yield new SeedPage(replica.getId(), true, authors, List.of(), List.of(), authors.size() < PAGE_SIZE);
            }
            case BOOKS -> {
                final List<Book> books = bookRepository.findAllAfter(request.after(), limit);
                final List<AuthorViewAMQP> authors = books.stream().flatMap(book -> book.getAuthors().stream())
                        .distinct().map(eventFactory::toEvent).toList();
                final List<BookViewAMQP> bookEvents = books.stream().map(eventFactory::toEvent).toList();
                final boolean last = books.size() < PAGE_SIZE;
                final List<GenreMergedAMQP> merges = last
                        ? genreRepository.findMerged().stream().map(GenreMergedAMQP::from).toList() : List.of();
                yield new SeedPage(replica.getId(), true, authors, bookEvents, merges, last);
            }
        };
    }
}
