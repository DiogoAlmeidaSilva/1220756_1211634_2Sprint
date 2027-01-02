package pt.psoft.g1.psoftg1.readermanagement.repositories;

import pt.psoft.g1.psoftg1.readermanagement.model.MembershipClosure;

import java.util.List;
import java.util.Optional;

public interface MembershipClosureRepository {
    Optional<MembershipClosure> findById(String closureId);

    List<MembershipClosure> findByReceivedAtLessThanEqualOrderByReceivedAt(long limit);

    MembershipClosure save(MembershipClosure closure);

    void delete(MembershipClosure closure);
}
