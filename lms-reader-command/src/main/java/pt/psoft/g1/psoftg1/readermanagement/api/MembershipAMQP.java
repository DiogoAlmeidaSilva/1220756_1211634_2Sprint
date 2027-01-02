package pt.psoft.g1.psoftg1.readermanagement.api;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import pt.psoft.g1.psoftg1.readermanagement.model.Membership;
import pt.psoft.g1.psoftg1.readermanagement.model.MembershipStatus;
import pt.psoft.g1.psoftg1.replication.ChangeStamp;

@JsonIgnoreProperties(ignoreUnknown = true)
public record MembershipAMQP(MembershipStatus status, String closureRefusal, Long version, Long modifiedAt,
        String modifiedBy) {

    public static MembershipAMQP from(Membership membership) {
        final ChangeStamp stamp = membership.getStamp();
        return new MembershipAMQP(membership.getStatus(), membership.getClosureRefusal(), stamp.getVersion(),
                stamp.getModifiedAt(), stamp.getModifiedBy());
    }

    public Membership toMembership() {
        if (status == null || version == null)
            throw new IllegalArgumentException("Missing status or version of the membership");
        return new Membership(status, closureRefusal, new ChangeStamp(version, modifiedAt, modifiedBy));
    }
}
