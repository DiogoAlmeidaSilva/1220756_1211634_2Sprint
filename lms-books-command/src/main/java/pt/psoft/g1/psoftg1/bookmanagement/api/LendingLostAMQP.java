package pt.psoft.g1.psoftg1.bookmanagement.api;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.UUID;

/**
 * The fields of the lms-lending event used by this service.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record LendingLostAMQP(UUID bookCopyId, String isbn) {
}
