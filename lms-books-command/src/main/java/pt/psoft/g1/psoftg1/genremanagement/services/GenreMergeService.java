package pt.psoft.g1.psoftg1.genremanagement.services;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pt.psoft.g1.psoftg1.bookmanagement.model.Book;
import pt.psoft.g1.psoftg1.bookmanagement.publishers.BookEventsPublisher;
import pt.psoft.g1.psoftg1.bookmanagement.repositories.BookRepository;
import pt.psoft.g1.psoftg1.exceptions.NotFoundException;
import pt.psoft.g1.psoftg1.genremanagement.api.GenreMergedAMQP;
import pt.psoft.g1.psoftg1.genremanagement.model.Genre;
import pt.psoft.g1.psoftg1.genremanagement.repositories.GenreRepository;
import pt.psoft.g1.psoftg1.outbox.Outbox;
import pt.psoft.g1.psoftg1.replication.ReplicaIdentity;
import pt.psoft.g1.psoftg1.shared.model.GenreEvents;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Merges a redundant genre into another one. Replicas can receive the merges, and the books, in different orders. So each
 * replica moves the books that it still has in the redundant genre, and when two merges contradict each other, such as A
 * into B and B into A, every replica keeps the oldest.
 * <p>
 * Known limitation: if two replicas merge the same genre into different ones at about the same time, such as A into B and
 * A into C, they all keep the oldest merge, but the books already moved by the other one stay in its target.
 */
@Service
@RequiredArgsConstructor
public class GenreMergeService {
    private final GenreRepository genreRepository;
    private final BookRepository bookRepository;
    private final BookEventsPublisher bookEventsPublisher;
    private final Outbox outbox;
    private final ReplicaIdentity replica;

    /**
     * @return number of books moved to the target genre. It is 0 if the same merge was already made.
     */
    @Transactional
    public int merge(String redundantName, String targetName) {
        final GenreMergedAMQP merge = new GenreMergedAMQP(redundantName, targetName, System.currentTimeMillis(),
                replica.getId());
        final Map<String, Genre> genres = lock(merge);
        final Genre redundant = genres.get(redundantName);
        if (redundant != null && targetName.equals(redundant.getMergedInto()))
            return 0;
        final Genre target = genres.get(targetName);
        if (redundant == null || redundant.isMerged())
            throw new NotFoundException("Cannot find genre " + redundantName);
        if (target == null || target.isMerged())
            throw new NotFoundException("Cannot find genre " + targetName);

        markAsMerged(redundant, merge);
        final int books = moveBooks(redundant, target);
        // After the books, so that the other replicas only have to move the ones that this replica did not know
        outbox.add(GenreEvents.GENRE_MERGED, merge);
        return books;
    }

    /**
     * Applies a merge made in another replica.
     *
     * @return whether it was new
     */
    @Transactional
    public boolean apply(GenreMergedAMQP merge) {
        final Map<String, Genre> genres = lock(merge);
        final Genre redundant = genres.computeIfAbsent(merge.redundantGenre(), this::create);
        final Genre target = genres.computeIfAbsent(merge.targetGenre(), this::create);
        if (redundant.isMerged() && !merge.isOlderThan(GenreMergedAMQP.from(redundant)))
            return false;

        final GenreMergedAMQP opposite = findNewestMergeBetween(target, redundant);
        if (opposite != null) {
            if (!merge.isOlderThan(opposite))
                return false;
            genreRepository.findByName(opposite.redundantGenre()).orElseThrow().undoMerge();
        }

        markAsMerged(redundant, merge);
        moveBooks(redundant, findInUse(target));
        return true;
    }

    @Transactional
    public void applyAndPublish(GenreMergedAMQP merge) {
        if (apply(merge))
            outbox.add(GenreEvents.GENRE_MERGED, merge);
    }

    /**
     * Genre for a name received in an event, which can have been merged or still be unknown here.
     */
    @Transactional
    public Genre findOrCreate(String name) {
        return findInUse(genreRepository.findByName(name).orElseGet(() -> create(name)));
    }

    private Genre findInUse(Genre genre) {
        Genre current = genre;
        while (current.isMerged())
            current = genreRepository.findByName(current.getMergedInto()).orElseThrow();
        return current;
    }

    /**
     * @return the newest of the merges that lead from one genre to the other, or null if none do
     */
    private GenreMergedAMQP findNewestMergeBetween(Genre from, Genre to) {
        GenreMergedAMQP newest = null;
        for (Genre genre = from; genre.isMerged(); genre = genreRepository.findByName(genre.getMergedInto())
                .orElseThrow()) {
            final GenreMergedAMQP merge = GenreMergedAMQP.from(genre);
            if (newest == null || newest.isOlderThan(merge))
                newest = merge;
            if (merge.targetGenre().equals(to.getGenre()))
                return newest;
        }
        return null;
    }

    private Map<String, Genre> lock(GenreMergedAMQP merge) {
        return genreRepository.lockByNames(List.of(merge.redundantGenre(), merge.targetGenre())).stream()
                .collect(Collectors.toMap(Genre::getGenre, Function.identity()));
    }

    private Genre create(String name) {
        return genreRepository.save(new Genre(name));
    }

    private static void markAsMerged(Genre redundant, GenreMergedAMQP merge) {
        redundant.mergeInto(merge.targetGenre(), merge.mergedAt(), merge.mergedBy());
    }

    private int moveBooks(Genre redundant, Genre target) {
        final List<Book> books = bookRepository.lockByGenre(redundant);
        for (Book book : books) {
            book.moveToGenre(target, replica.getId());
            bookEventsPublisher.sendBookUpdated(bookRepository.save(book));
        }
        return books.size();
    }
}
