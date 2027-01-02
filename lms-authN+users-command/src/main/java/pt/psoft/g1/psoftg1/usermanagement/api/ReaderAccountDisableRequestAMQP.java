package pt.psoft.g1.psoftg1.usermanagement.api;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * @param closureId
 *            identifies, in lms-reader-command, the closure of the membership that waits for the answer
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ReaderAccountDisableRequestAMQP(String closureId, String username) {
}
