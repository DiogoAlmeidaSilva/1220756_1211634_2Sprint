package pt.psoft.g1.psoftg1.genremanagement.services;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pt.psoft.g1.psoftg1.genremanagement.api.GenreMergedAMQP;
import pt.psoft.g1.psoftg1.genremanagement.model.Genre;
import pt.psoft.g1.psoftg1.genremanagement.repositories.GenreRepository;
import pt.psoft.g1.psoftg1.outbox.Outbox;
import pt.psoft.g1.psoftg1.readermanagement.model.ReaderDetails;
import pt.psoft.g1.psoftg1.readermanagement.publishers.ReaderEventsPublisher;
import pt.psoft.g1.psoftg1.readermanagement.repositories.ReaderRepository;
import pt.psoft.g1.psoftg1.replication.ReplicaIdentity;
import pt.psoft.g1.psoftg1.shared.model.GenreEvents;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Merges a redundant genre into another one. Replicas can receive the merges, and the readers, in different orders. So each
 * replica moves the readers that it still has in the redundant genre, and when two merges contradict each other, such as A
 * into B and B into A, every replica keeps the oldest.
 * <p>
 * Known limitation: if two replicas merge the same genre into different ones at about the same time, such as A into B and
 * A into C, they all keep the oldest merge, but the readers already moved by the other one stay in its target.
 */
@Service
@RequiredArgsConstructor
public class GenreMergeService {
    private final GenreRepository genreRepository;
    private final ReaderRepository readerRepository;
    private final ReaderEventsPublisher readerEventsPublisher;
    private final Outbox outbox;
    private final ReplicaIdentity replica;

    /**
     * Applies a merge made in another replica or service.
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
        moveReaders(redundant, findInUse(target));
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

    private void moveReaders(Genre redundant, Genre target) {
        for (ReaderDetails reader : readerRepository.lockByInterest(redundant)) {
            // The reader can have removed it while this transaction waited for the lock
            if (!reader.getInterestList().contains(redundant))
                continue;
            reader.replaceInterest(redundant, target, replica.getId());
            final ReaderDetails saved = readerRepository.save(reader);
            // The other services only know the reader after its account is confirmed
            if (saved.getPendingAccountId() == null)
                readerEventsPublisher.sendReaderUpdated(saved);
        }
    }
}
