package pt.psoft.g1.psoftg1.replication.seed;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pt.psoft.g1.psoftg1.replication.ReplicaIdentity;
import pt.psoft.g1.psoftg1.usermanagement.api.UserViewAMQP;
import pt.psoft.g1.psoftg1.usermanagement.repositories.UserRepository;

import java.util.List;

@Service
@RequiredArgsConstructor
public class SeedPageReader {
    static final int PAGE_SIZE = 50;

    private final UserRepository userRepository;
    private final ReplicaIdentity replica;

    @Transactional(readOnly = true)
    public SeedPage read(SeedRequest request) {
        final List<UserViewAMQP> users = userRepository.findAllAfter(request.after(), PageRequest.of(0, PAGE_SIZE))
                .stream().map(UserViewAMQP::from).toList();
        return new SeedPage(replica.getId(), users, users.size() < PAGE_SIZE);
    }
}
