package pt.psoft.g1.psoftg1.lendingmanagement.api;

/**
 * The fields of the lms-reader events used by this service.
 */
public record ReaderViewAMQP(String readerNumber, String username, Long version, Long modifiedAt, String modifiedBy) {
}
