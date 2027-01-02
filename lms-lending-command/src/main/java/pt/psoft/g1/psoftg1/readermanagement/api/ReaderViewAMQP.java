package pt.psoft.g1.psoftg1.readermanagement.api;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * The fields of the lms-reader events used by this service.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class ReaderViewAMQP {
    private String readerNumber;
    private String username;
    private Long version;
    private Long modifiedAt;
    private String modifiedBy;
    /** Null if it is not known. */
    private MembershipAMQP membership;

    public ReaderViewAMQP(String readerNumber, String username, Long version, Long modifiedAt, String modifiedBy) {
        this(readerNumber, username, version, modifiedAt, modifiedBy, null);
    }
}
