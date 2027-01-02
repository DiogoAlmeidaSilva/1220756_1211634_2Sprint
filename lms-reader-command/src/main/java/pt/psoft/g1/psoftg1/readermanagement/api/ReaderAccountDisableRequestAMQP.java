package pt.psoft.g1.psoftg1.readermanagement.api;

/**
 * @param accountId
 *            null if it is not known. The account is then found by its username
 */
public record ReaderAccountDisableRequestAMQP(String closureId, Long accountId, String username) {
}
