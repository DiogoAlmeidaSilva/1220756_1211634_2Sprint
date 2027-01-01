package pt.psoft.g1.psoftg1.readermanagement.api;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * @param userId
 *            chosen by lms-reader-command, so that a repeated request does not create a second account
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ReaderAccountRequestAMQP(Long userId, String username, String passwordHash, String name) {
}
