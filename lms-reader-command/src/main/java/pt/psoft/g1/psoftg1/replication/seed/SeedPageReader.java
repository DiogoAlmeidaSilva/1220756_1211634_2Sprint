package pt.psoft.g1.psoftg1.replication.seed;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pt.psoft.g1.psoftg1.genremanagement.api.GenreMergedAMQP;
import pt.psoft.g1.psoftg1.genremanagement.repositories.GenreRepository;
import pt.psoft.g1.psoftg1.readermanagement.api.ReaderViewAMQP;
import pt.psoft.g1.psoftg1.readermanagement.repositories.ReaderRepository;
import pt.psoft.g1.psoftg1.replication.ReaderEventFactory;
import pt.psoft.g1.psoftg1.replication.ReplicaIdentity;

import java.util.List;

@Service
@RequiredArgsConstructor
public class SeedPageReader {
    static final int PAGE_SIZE = 50;

    private final ReaderRepository readerRepository;
    private final GenreRepository genreRepository;
    private final ReaderEventFactory eventFactory;
    private final ReplicaIdentity replica;

    @Transactional(readOnly = true)
    public SeedPage read(SeedRequest request) {
        final List<ReaderViewAMQP> readers = readerRepository
                .findAllAfter(request.after(), PageRequest.of(0, PAGE_SIZE)).stream().map(eventFactory::toEvent)
                .toList();
        final boolean last = readers.size() < PAGE_SIZE;
        final List<GenreMergedAMQP> merges = last
                ? genreRepository.findMerged().stream().map(GenreMergedAMQP::from).toList() : List.of();
        return new SeedPage(replica.getId(), readers, merges, last);
    }
}
