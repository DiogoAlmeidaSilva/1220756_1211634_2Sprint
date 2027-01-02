package pt.psoft.g1.psoftg1.readermanagement.api;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Answer of lms-lending-command, or of lms-authN+users-command after it disables the account.
 *
 * @param reason
 *            why the closure was refused, or null
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record MembershipClosureResultAMQP(String closureId, String reason) {
}
