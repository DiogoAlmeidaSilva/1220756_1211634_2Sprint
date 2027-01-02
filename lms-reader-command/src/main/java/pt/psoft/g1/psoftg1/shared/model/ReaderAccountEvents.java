package pt.psoft.g1.psoftg1.shared.model;

/**
 * Login account of a reader, created with the reader and disabled when the membership is closed: lms-reader-command asks
 * for it and lms-authN+users-command answers.
 * Both services have this contract, so a change must be made in the two.
 */
public interface ReaderAccountEvents {
    /** Sent to the exchange of the readers. */
    String ACCOUNT_REQUESTED = "READER_ACCOUNT_REQUESTED";

    String ACCOUNT_DISABLE_REQUESTED = "READER_ACCOUNT_DISABLE_REQUESTED";
    /** Sent to the exchange of the users. */
    String ACCOUNT_CREATED = "READER_ACCOUNT_CREATED";
    String ACCOUNT_REJECTED = "READER_ACCOUNT_REJECTED";
    String ACCOUNT_DISABLED = "READER_ACCOUNT_DISABLED";

    /** Shared by all the replicas of lms-authN+users-command. */
    String REQUESTS_QUEUE = "LMS.users.reader-accounts";
    String REQUESTS_DEAD_LETTER_QUEUE = REQUESTS_QUEUE + ".dlq";
}
