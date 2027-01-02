package pt.psoft.g1.psoftg1.replication;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pt.psoft.g1.psoftg1.genremanagement.model.Genre;
import pt.psoft.g1.psoftg1.genremanagement.repositories.GenreRepository;
import pt.psoft.g1.psoftg1.genremanagement.services.GenreMergeService;
import pt.psoft.g1.psoftg1.outbox.Outbox;
import pt.psoft.g1.psoftg1.readermanagement.api.ReaderViewAMQP;
import pt.psoft.g1.psoftg1.readermanagement.model.ReaderDetails;
import pt.psoft.g1.psoftg1.readermanagement.model.ReaderNumber;
import pt.psoft.g1.psoftg1.readermanagement.repositories.ReaderRepository;
import pt.psoft.g1.psoftg1.shared.model.ReaderEvents;
import pt.psoft.g1.psoftg1.shared.repositories.PhotoRepository;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class ReaderReplicationService {
    private final ReaderRepository readerRepository;
    private final GenreRepository genreRepository;
    private final GenreMergeService genreMergeService;
    private final PhotoRepository photoRepository;
    private final PhotoTransfer photoTransfer;
    private final Outbox outbox;

    @Transactional
    public boolean apply(ReaderViewAMQP event) {
        final Optional<ReaderDetails> existing = readerRepository.findByReaderNumber(event.getReaderNumber());
        if (existing.isEmpty()) {
            final ReaderDetails reader = new ReaderDetails(new ReaderNumber(event.getReaderNumber()),
                    event.getUsername(), event.getFullName(), event.getBirthDate(), event.getPhoneNumber(),
                    event.isGdprConsent(), event.isMarketingConsent(), event.isThirdPartySharingConsent(),
                    event.getPhoto() == null ? null : event.getPhoto().getFileName(),
                    findInterests(event.getInterestList()));
            reader.markCreated(event.contentStamp(), event.getPhotoStamp());
            reader.learnAccountId(event.getAccountId());
            replaceMembership(reader, event);
            readerRepository.save(reader);
            photoTransfer.store(event.getPhoto());
            return true;
        }

        final ReaderDetails reader = existing.get();
        final boolean newContent = event.contentStamp().isNewerThan(reader.getContentStamp());
        final boolean newPhoto = event.getPhotoStamp().isNewerThan(reader.getPhotoStamp());
        if (newContent)
            reader.replaceContent(event.getUsername(), event.getFullName(), event.getBirthDate(),
                    event.getPhoneNumber(), event.isGdprConsent(), event.isMarketingConsent(),
                    event.isThirdPartySharingConsent(), findInterests(event.getInterestList()), event.contentStamp());
        if (newPhoto)
            replacePhoto(reader, event.getPhoto(), event.getPhotoStamp());
        reader.learnAccountId(event.getAccountId());
        final boolean newMembership = replaceMembership(reader, event);
        return newContent || newPhoto || newMembership;
    }

    private static boolean replaceMembership(ReaderDetails reader, ReaderViewAMQP event) {
        return event.getMembership() != null && reader.replaceMembership(event.getMembership().toMembership());
    }

    @Transactional
    public void applyAndPublish(ReaderViewAMQP event) {
        if (apply(event))
            outbox.add(ReaderEvents.READER_UPDATED, event);
    }

    private List<Genre> findInterests(List<String> names) {
        genreRepository.lockForUse(names);
        // Two of the names can be the same genre after a merge
        final Set<Genre> interests = new LinkedHashSet<>();
        for (String name : names)
            interests.add(genreMergeService.findOrCreate(name));
        return new ArrayList<>(interests);
    }

    private void replacePhoto(ReaderDetails reader, PhotoAMQP newPhoto, ChangeStamp stamp) {
        final String oldFile = reader.getPhoto() == null ? null : reader.getPhoto().getPhotoFile();
        final String newFile = newPhoto == null ? null : newPhoto.getFileName();
        reader.replacePhoto(newFile, stamp);
        photoTransfer.store(newPhoto);
        if (oldFile != null && !oldFile.equals(newFile)) {
            photoRepository.deleteByPhotoFile(oldFile);
            photoTransfer.delete(oldFile);
        }
    }
}
