package pt.psoft.g1.psoftg1.replication.seed;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pt.psoft.g1.psoftg1.readermanagement.api.LendingLostAMQP;
import pt.psoft.g1.psoftg1.readermanagement.api.ReaderViewAMQP;
import pt.psoft.g1.psoftg1.readermanagement.model.ReaderBlock;
import pt.psoft.g1.psoftg1.readermanagement.repositories.ReaderBlockRepository;
import pt.psoft.g1.psoftg1.readermanagement.repositories.ReaderRepository;
import pt.psoft.g1.psoftg1.replication.ReaderEventFactory;
import pt.psoft.g1.psoftg1.replication.ReplicaIdentity;

import java.util.List;

@Service
@RequiredArgsConstructor
public class SeedPageReader {
    static final int PAGE_SIZE = 50;

    private final ReaderRepository readerRepository;
    private final ReaderBlockRepository readerBlockRepository;
    private final ReaderEventFactory eventFactory;
    private final ReplicaIdentity replica;

    @Transactional(readOnly = true)
    public SeedPage read(SeedRequest request) {
        final List<ReaderViewAMQP> readers = readerRepository
                .findAllAfter(request.after(), PageRequest.of(0, PAGE_SIZE)).stream().map(eventFactory::toEvent)
                .toList();
        final boolean last = readers.size() < PAGE_SIZE;
        final List<LendingLostAMQP> blocks = last
                ? readerBlockRepository.findAll().stream().map(SeedPageReader::toEvent).toList() : List.of();
        return new SeedPage(replica.getId(), readers, blocks, last);
    }

    private static LendingLostAMQP toEvent(ReaderBlock block) {
        return new LendingLostAMQP(block.getLendingNumber(), block.getReaderNumber(), block.getBookCopyId(),
                block.getBlockedAt().toString());
    }
}
