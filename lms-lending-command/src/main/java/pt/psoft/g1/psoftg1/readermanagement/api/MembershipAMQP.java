package pt.psoft.g1.psoftg1.readermanagement.api;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * @param version
 *            only of the membership, because it changes independently of the other data of the reader
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record MembershipAMQP(String status, Long version, Long modifiedAt, String modifiedBy) {
}
