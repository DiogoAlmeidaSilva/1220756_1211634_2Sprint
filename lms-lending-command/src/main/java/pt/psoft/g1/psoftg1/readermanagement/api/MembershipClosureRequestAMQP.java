package pt.psoft.g1.psoftg1.readermanagement.api;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record MembershipClosureRequestAMQP(String closureId, String readerNumber, String username,
        MembershipAMQP membership) {
}
