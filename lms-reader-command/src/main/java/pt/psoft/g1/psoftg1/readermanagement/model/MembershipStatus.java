package pt.psoft.g1.psoftg1.readermanagement.model;

public enum MembershipStatus {
    ACTIVE,
    /** Waiting for the verification of the lendings. */
    CLOSING,
    /** There are no active lendings, so the closure can no longer be refused. */
    DISABLING_ACCOUNT,
    CLOSED
}
