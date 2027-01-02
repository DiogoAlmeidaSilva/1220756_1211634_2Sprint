package pt.psoft.g1.psoftg1.readermanagement.api;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import pt.psoft.g1.psoftg1.replication.ChangeStamp;

@JsonIgnoreProperties(ignoreUnknown = true)
public record MembershipAMQP(String status, String closureRefusal, Long version, Long modifiedAt, String modifiedBy) {
    public ChangeStamp stamp() {
        return new ChangeStamp(version, modifiedAt, modifiedBy);
    }
}
