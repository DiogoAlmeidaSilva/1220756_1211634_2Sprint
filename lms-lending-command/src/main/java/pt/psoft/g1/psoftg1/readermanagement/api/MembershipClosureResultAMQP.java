package pt.psoft.g1.psoftg1.readermanagement.api;

/**
 * @param reason
 *            why the closure was refused, or null if it was approved
 */
public record MembershipClosureResultAMQP(String closureId, String reason) {
}
