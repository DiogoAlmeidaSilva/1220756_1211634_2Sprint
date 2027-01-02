package pt.psoft.g1.psoftg1.replication;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import pt.psoft.g1.psoftg1.readermanagement.api.MembershipAMQP;
import pt.psoft.g1.psoftg1.readermanagement.api.ReaderViewAMQP;
import pt.psoft.g1.psoftg1.readermanagement.model.Reader;
import pt.psoft.g1.psoftg1.readermanagement.model.ReaderPhoto;
import pt.psoft.g1.psoftg1.readermanagement.repositories.ReaderPhotoRepository;
import pt.psoft.g1.psoftg1.readermanagement.repositories.ReaderRepository;

import java.time.LocalDate;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class ReaderReplicationService {
    private final ReaderRepository readerRepository;
    private final ReaderPhotoRepository photoRepository;
    private final TransactionTemplate transaction;

    /**
     * The seed and the listener can bring the same reader at the same time. The transaction ends before the next event
     * is compared.
     */
    public synchronized boolean apply(ReaderViewAMQP event) {
        return Boolean.TRUE.equals(transaction.execute(status -> applyIfNewer(event)));
    }

    private boolean applyIfNewer(ReaderViewAMQP event) {
        final Optional<Reader> existing = readerRepository.findById(event.getReaderNumber());
        final boolean newContent = existing
                .map(reader -> event.contentStamp().isNewerThan(reader.getContentStamp())).orElse(true);
        final boolean newPhoto = existing
                .map(reader -> event.getPhotoStamp().isNewerThan(reader.getPhotoStamp())).orElse(true);
        final boolean newMembership = isNewMembership(event.getMembership(), existing);
        if (!newContent && !newPhoto && !newMembership)
            return false;

        final Reader received = toReader(event);
        final Reader content = newContent ? received : existing.get();
        final Reader photo = newPhoto ? received : existing.get();
        final Reader membership = newMembership || existing.isEmpty() ? received : existing.get();
        readerRepository.save(content.toBuilder().photoFile(photo.getPhotoFile()).photoStamp(photo.getPhotoStamp())
                .membershipStatus(membership.getMembershipStatus()).closureRefusal(membership.getClosureRefusal())
                .membershipStamp(membership.getMembershipStamp()).build());
        if (newPhoto)
            savePhoto(event);
        return true;
    }

    private static boolean isNewMembership(MembershipAMQP membership, Optional<Reader> existing) {
        return membership != null && existing.map(Reader::getMembershipStamp)
                .map(stamp -> membership.stamp().isNewerThan(stamp)).orElse(true);
    }

    private void savePhoto(ReaderViewAMQP event) {
        if (event.getPhoto() != null)
            photoRepository.save(new ReaderPhoto(event.getReaderNumber(), event.getPhoto().getContent()));
        else
            photoRepository.deleteById(event.getReaderNumber());
    }

    private static Reader toReader(ReaderViewAMQP event) {
        final MembershipAMQP membership = event.getMembership();
        return Reader.builder().readerNumber(event.getReaderNumber()).username(event.getUsername())
                .fullName(event.getFullName()).birthDate(LocalDate.parse(event.getBirthDate()))
                .phoneNumber(event.getPhoneNumber()).gdprConsent(event.isGdprConsent())
                .marketingConsent(event.isMarketingConsent())
                .thirdPartySharingConsent(event.isThirdPartySharingConsent())
                .interestList(event.getInterestList().stream().distinct().toList())
                .photoFile(event.getPhoto() == null ? null : event.getPhoto().getFileName())
                .contentStamp(event.contentStamp()).photoStamp(event.getPhotoStamp())
                .membershipStatus(membership == null ? null : membership.status())
                .closureRefusal(membership == null ? null : membership.closureRefusal())
                .membershipStamp(membership == null ? null : membership.stamp()).build();
    }
}
