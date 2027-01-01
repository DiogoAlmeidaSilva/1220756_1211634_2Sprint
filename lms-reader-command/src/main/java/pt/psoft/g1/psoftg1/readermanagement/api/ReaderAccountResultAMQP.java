package pt.psoft.g1.psoftg1.readermanagement.api;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * @param reason
 *            why the account was rejected, null if it was created
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ReaderAccountResultAMQP(Long userId, String reason) {
}
