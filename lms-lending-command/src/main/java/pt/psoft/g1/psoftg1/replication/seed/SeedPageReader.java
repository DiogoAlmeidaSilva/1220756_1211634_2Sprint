package pt.psoft.g1.psoftg1.replication.seed;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pt.psoft.g1.psoftg1.lendingmanagement.api.LendingViewAMQP;
import pt.psoft.g1.psoftg1.lendingmanagement.api.LendingViewAMQPMapper;
import pt.psoft.g1.psoftg1.lendingmanagement.repositories.LendingRepository;
import pt.psoft.g1.psoftg1.readermanagement.api.MembershipAMQP;
import pt.psoft.g1.psoftg1.readermanagement.api.ReaderViewAMQP;
import pt.psoft.g1.psoftg1.readermanagement.model.Membership;
import pt.psoft.g1.psoftg1.readermanagement.model.ReaderDetails;
import pt.psoft.g1.psoftg1.readermanagement.repositories.ReaderRepository;
import pt.psoft.g1.psoftg1.replication.ChangeStamp;
import pt.psoft.g1.psoftg1.replication.ReplicaIdentity;

import java.util.List;

@Service
@RequiredArgsConstructor
public class SeedPageReader {
    static final int PAGE_SIZE = 50;

    private final ReaderRepository readerRepository;
    private final LendingRepository lendingRepository;
    private final LendingViewAMQPMapper lendingMapper;
    private final ReplicaIdentity replica;

    @Transactional(readOnly = true)
    public SeedPage read(SeedRequest request) {
        final Pageable limit = PageRequest.of(0, PAGE_SIZE);
        return switch (request.kind()) {
            case READERS -> {
                final List<ReaderViewAMQP> readers = readerRepository.findAllAfter(request.after(), limit).stream()
                        .map(SeedPageReader::toEvent).toList();
                yield new SeedPage(replica.getId(), readers, List.of(), readers.size() < PAGE_SIZE);
            }
            case LENDINGS -> {
                final List<LendingViewAMQP> lendings = lendingRepository.findAllAfter(request.after(), limit).stream()
                        .map(lendingMapper::toLendingViewAMQP).toList();
                yield new SeedPage(replica.getId(), List.of(), lendings, lendings.size() < PAGE_SIZE);
            }
        };
    }

    private static ReaderViewAMQP toEvent(ReaderDetails reader) {
        final ChangeStamp stamp = reader.getChangeStamp();
        return new ReaderViewAMQP(reader.getReaderNumber(), reader.getUsername(), reader.getSourceVersion(),
                stamp == null ? null : stamp.getModifiedAt(), stamp == null ? null : stamp.getModifiedBy(), toEvent(reader.getMembership()));
    }

    private static MembershipAMQP toEvent(Membership membership) {
        if (membership == null)
            return null;
        final ChangeStamp stamp = membership.getChangeStamp();
        return new MembershipAMQP(membership.getStatus(), membership.getVersion(),
                stamp == null ? null : stamp.getModifiedAt(), stamp == null ? null : stamp.getModifiedBy());
    }
}
