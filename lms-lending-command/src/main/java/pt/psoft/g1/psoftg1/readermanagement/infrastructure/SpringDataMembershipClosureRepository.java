package pt.psoft.g1.psoftg1.readermanagement.infrastructure;

import org.springframework.data.repository.CrudRepository;
import pt.psoft.g1.psoftg1.readermanagement.model.MembershipClosure;
import pt.psoft.g1.psoftg1.readermanagement.repositories.MembershipClosureRepository;

public interface SpringDataMembershipClosureRepository
        extends MembershipClosureRepository, CrudRepository<MembershipClosure, String> {
}
