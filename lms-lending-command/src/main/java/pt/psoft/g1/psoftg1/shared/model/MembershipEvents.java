package pt.psoft.g1.psoftg1.shared.model;

/**
 * Closure of the membership of a reader, coordinated by lms-reader-command, which asks this service to verify that the
 * reader has no active lendings. Both services have this contract, so a change must be made in the two.
 */
public interface MembershipEvents {
    /** Sent to the exchange of the readers. */
    String CLOSURE_REQUESTED = "MEMBERSHIP_CLOSURE_REQUESTED";
    /** Shared by all the replicas of this service. */
    String CLOSURES_QUEUE = "LMS.lendings.membership-closures";
    String CLOSURES_DEAD_LETTER_QUEUE = CLOSURES_QUEUE + ".dlq";

    /** Sent to the exchange of the lendings. */
    String CLOSURE_APPROVED = "MEMBERSHIP_CLOSURE_APPROVED";
    String CLOSURE_REFUSED = "MEMBERSHIP_CLOSURE_REFUSED";
}
