package pt.psoft.g1.psoftg1.replication;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import pt.psoft.g1.psoftg1.genremanagement.model.Genre;
import pt.psoft.g1.psoftg1.readermanagement.api.MembershipAMQP;
import pt.psoft.g1.psoftg1.readermanagement.api.ReaderViewAMQP;
import pt.psoft.g1.psoftg1.readermanagement.model.ReaderDetails;

import java.util.List;

@Component
@RequiredArgsConstructor
public class ReaderEventFactory {
    private final PhotoTransfer photoTransfer;

    public ReaderViewAMQP toEvent(ReaderDetails reader) {
        final ReaderViewAMQP event = new ReaderViewAMQP();
        event.setReaderNumber(reader.getReaderNumber());
        event.setUsername(reader.getUsername());
        event.setFullName(reader.getName());
        event.setBirthDate(reader.getBirthDate().getBirthDate().toString());
        event.setPhoneNumber(reader.getPhoneNumber());
        event.setGdprConsent(reader.isGdprConsent());
        event.setMarketingConsent(reader.isMarketingConsent());
        event.setThirdPartySharingConsent(reader.isThirdPartySharingConsent());
        event.setInterestList(reader.getInterestList() == null ? List.of()
                : reader.getInterestList().stream().map(Genre::getGenre).toList());
        event.setPhoto(photoTransfer.toEvent(reader.getPhoto()));
        event.setVersion(reader.getVersion());
        event.setModifiedAt(reader.getContentStamp().getModifiedAt());
        event.setModifiedBy(reader.getContentStamp().getModifiedBy());
        event.setPhotoStamp(reader.getPhotoStamp());
        event.setAccountId(reader.getAccountId());
        event.setMembership(MembershipAMQP.from(reader.getMembership()));
        return event;
    }
}
