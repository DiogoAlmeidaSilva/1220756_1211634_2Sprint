package pt.psoft.g1.psoftg1.shared.model;

/**
 * Closure of the membership of a reader, coordinated by lms-reader-command: lms-lending-command verifies that there are
 * no active lendings and then lms-authN+users-command disables the account. Each service has its part of this contract,
 * so a change must be made in all of them.
 */
public interface MembershipEvents {
    /** Sent to the exchange of the readers. */
    String CLOSURE_REQUESTED = "MEMBERSHIP_CLOSURE_REQUESTED";
    /** Shared by all the replicas of lms-lending-command. */
    String CLOSURES_QUEUE = "LMS.lendings.membership-closures";
    String CLOSURES_DEAD_LETTER_QUEUE = CLOSURES_QUEUE + ".dlq";

    /** Sent by lms-lending-command to its exchange. */
    String LENDINGS_EXCHANGE = "LMS.lendings";
    String CLOSURE_APPROVED = "MEMBERSHIP_CLOSURE_APPROVED";
    String CLOSURE_REFUSED = "MEMBERSHIP_CLOSURE_REFUSED";
}
