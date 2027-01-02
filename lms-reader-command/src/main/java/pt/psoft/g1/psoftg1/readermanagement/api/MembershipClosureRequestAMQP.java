package pt.psoft.g1.psoftg1.readermanagement.api;

/**
 * @param membership
 *            also sent here, so that the lendings are blocked even if this request arrives before the changed reader
 */
public record MembershipClosureRequestAMQP(String closureId, String readerNumber, String username,
        MembershipAMQP membership) {
}
