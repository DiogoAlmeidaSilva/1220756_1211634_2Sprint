package pt.psoft.g1.psoftg1.replication;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pt.psoft.g1.psoftg1.genremanagement.model.Genre;
import pt.psoft.g1.psoftg1.genremanagement.repositories.GenreRepository;
import pt.psoft.g1.psoftg1.outbox.Outbox;
import pt.psoft.g1.psoftg1.readermanagement.api.LendingLostAMQP;
import pt.psoft.g1.psoftg1.readermanagement.api.ReaderViewAMQP;
import pt.psoft.g1.psoftg1.readermanagement.model.ReaderBlock;
import pt.psoft.g1.psoftg1.readermanagement.model.ReaderDetails;
import pt.psoft.g1.psoftg1.readermanagement.model.ReaderNumber;
import pt.psoft.g1.psoftg1.readermanagement.repositories.ReaderBlockRepository;
import pt.psoft.g1.psoftg1.readermanagement.repositories.ReaderRepository;
import pt.psoft.g1.psoftg1.shared.model.ReaderEvents;
import pt.psoft.g1.psoftg1.shared.repositories.PhotoRepository;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class ReaderReplicationService {
    private final ReaderRepository readerRepository;
    private final ReaderBlockRepository readerBlockRepository;
    private final GenreRepository genreRepository;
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
        return newContent || newPhoto;
    }

    @Transactional
    public void apply(LendingLostAMQP event) {
        if (event.lendingNumber() == null || event.readerNumber() == null || event.bookCopyId() == null
                || event.lostDate() == null)
            throw new IllegalArgumentException("Missing lendingNumber, readerNumber, bookCopyId or lostDate");

        if (!readerBlockRepository.existsById(event.lendingNumber()))
            readerBlockRepository.save(new ReaderBlock(event.lendingNumber(), event.readerNumber(),
                    event.bookCopyId(), date(event.lostDate())));
    }

    private static LocalDate date(String value) {
        try {
            return LocalDate.parse(value);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Invalid date " + value, e);
        }
    }

    @Transactional
    public void applyAndPublish(ReaderViewAMQP event) {
        if (apply(event))
            outbox.add(ReaderEvents.READER_UPDATED, event);
    }

    private List<Genre> findInterests(List<String> names) {
        final List<Genre> interests = new ArrayList<>();
        for (String name : names)
            interests.add(genreRepository.findByString(name)
                    .orElseGet(() -> genreRepository.save(new Genre(name))));
        return interests;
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
