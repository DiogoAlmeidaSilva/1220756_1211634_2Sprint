package pt.psoft.g1.psoftg1.usermanagement.api;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * @param closureId
 *            identifies, in lms-reader-command, the closure of the membership that waits for the answer
 * @param accountId
 *            null if lms-reader-command does not know it. The account is then found by its username
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ReaderAccountDisableRequestAMQP(String closureId, Long accountId, String username) {
}
