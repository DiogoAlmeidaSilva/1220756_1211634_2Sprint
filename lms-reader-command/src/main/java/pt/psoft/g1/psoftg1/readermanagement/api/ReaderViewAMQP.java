package pt.psoft.g1.psoftg1.readermanagement.api;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;
import lombok.NoArgsConstructor;
import pt.psoft.g1.psoftg1.replication.ChangeStamp;
import pt.psoft.g1.psoftg1.replication.PhotoAMQP;

import java.util.List;

@Data
@NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class ReaderViewAMQP {
    private String readerNumber;
    private String username;
    private String fullName;
    private String birthDate;
    private String phoneNumber;
    private boolean gdprConsent;
    private boolean marketingConsent;
    private boolean thirdPartySharingConsent;
    private List<String> interestList;
    private PhotoAMQP photo;
    private ChangeStamp photoStamp = ChangeStamp.initial();
    private Long accountId;
    /** Null if it was sent by a version of this service that did not have it. */
    private MembershipAMQP membership;
    private Long version;
    private Long modifiedAt;
    private String modifiedBy;

    public ChangeStamp contentStamp() {
        return new ChangeStamp(version - photoStamp.getVersion(), modifiedAt, modifiedBy);
    }
}
