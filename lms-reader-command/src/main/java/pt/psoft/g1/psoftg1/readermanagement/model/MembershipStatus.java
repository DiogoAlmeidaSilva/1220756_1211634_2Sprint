package pt.psoft.g1.psoftg1.readermanagement.model;

public enum MembershipStatus {
    ACTIVE,
    /** Waiting for the verification of the lendings and for the account to be disabled. */
    CLOSING,
    CLOSED
}
