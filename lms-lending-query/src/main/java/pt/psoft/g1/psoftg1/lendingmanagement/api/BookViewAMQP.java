package pt.psoft.g1.psoftg1.lendingmanagement.api;

/**
 * The fields of the lms-books events used by this service.
 */
public record BookViewAMQP(String isbn, String title, Long version, Long modifiedAt, String modifiedBy) {
}
