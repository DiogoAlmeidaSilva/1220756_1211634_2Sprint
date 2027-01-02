package pt.psoft.g1.psoftg1.readermanagement.services;

import java.util.LinkedHashSet;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import pt.psoft.g1.psoftg1.genremanagement.model.Genre;
import pt.psoft.g1.psoftg1.genremanagement.repositories.GenreRepository;
import pt.psoft.g1.psoftg1.exceptions.ConflictException;
import pt.psoft.g1.psoftg1.exceptions.NotFoundException;
import pt.psoft.g1.psoftg1.readermanagement.model.MembershipStatus;
import pt.psoft.g1.psoftg1.readermanagement.model.ReaderDetails;
import pt.psoft.g1.psoftg1.readermanagement.model.ReaderNumber;
import pt.psoft.g1.psoftg1.readermanagement.publishers.ReaderEventsPublisher;
import pt.psoft.g1.psoftg1.readermanagement.repositories.ReaderRepository;
import pt.psoft.g1.psoftg1.replication.ChangeStamp;
import pt.psoft.g1.psoftg1.replication.ReplicaIdentity;
import pt.psoft.g1.psoftg1.shared.repositories.ForbiddenNameRepository;
import pt.psoft.g1.psoftg1.shared.repositories.PhotoRepository;
import pt.psoft.g1.psoftg1.usermanagement.model.Password;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;

@Service
@RequiredArgsConstructor
public class ReaderServiceImpl implements ReaderService {
    private final ReaderRepository readerRepo;
    private final GenreRepository genreRepo;
    private final ForbiddenNameRepository forbiddenNameRepository;
    private final PhotoRepository photoRepository;
    private final ReaderEventsPublisher readerEventsPublisher;
    private final ReplicaIdentity replica;


    @Override
    @Transactional
    public ReaderDetails create(CreateReaderRequest request, String photoURI) {
        if (readerRepo.findByUsername(request.getUsername()).isPresent()) {
            throw new ConflictException("Username already exists!");
        }

        new Password(request.getPassword());

        Iterable<String> words = List.of(request.getFullName().split("\\s+"));
        for (String word : words){
            if(!forbiddenNameRepository.findByForbiddenNameIsContained(word).isEmpty()) {
                throw new IllegalArgumentException("Name contains a forbidden word");
            }
        }

        List<String> stringInterestList = request.getInterestList();
        List<Genre> interestList = this.getGenreListFromStringList(stringInterestList);
        /*if(stringInterestList != null && !stringInterestList.isEmpty()) {
            request.setInterestList(this.getGenreListFromStringList(stringInterestList));
        }*/

        /*
         * Since photos can be null (no photo uploaded) that means the URI can be null as well.
         * To avoid the client sending false data, photoURI has to be set to any value / null
         * according to the MultipartFile photo object
         *
         * That means:
         * - photo = null && photoURI = null -> photo is removed
         * - photo = null && photoURI = validString -> ignored
         * - photo = validFile && photoURI = null -> ignored
         * - photo = validFile && photoURI = validString -> photo is set
         * */

        MultipartFile photo = request.getPhoto();
        if(photo == null && photoURI != null || photo != null && photoURI == null) {
            request.setPhoto(null);
        }

        final ReaderDetails reader = new ReaderDetails(ReaderNumber.generate(), request.getUsername(),
                request.getFullName(), request.getBirthDate(), request.getPhoneNumber(), request.getGdpr(),
                request.getMarketing(), request.getThirdParty(), photoURI, interestList);
        final ChangeStamp stamp = ChangeStamp.createdBy(replica.getId());
        reader.markCreated(stamp, stamp);
        reader.awaitAccount(ThreadLocalRandom.current().nextLong(1, Long.MAX_VALUE));
        final ReaderDetails savedReader = readerRepo.save(reader);
        // The other services only know the reader after its account is created, see ReaderAccountService
        readerEventsPublisher.sendAccountRequested(savedReader,
                new BCryptPasswordEncoder().encode(request.getPassword()));
        return savedReader;
    }

    @Override
    @Transactional
    public ReaderDetails update(final String username, final UpdateReaderRequest request, final long desiredVersion, String photoURI){
        final ReaderDetails readerDetails = readerRepo.findByUsernameWithAccount(username)
                .orElseThrow(() -> new NotFoundException("Cannot find reader"));

        requireActiveMembership(readerDetails);

        if(request.getPassword() != null
                || request.getUsername() != null && !request.getUsername().equals(readerDetails.getUsername())) {
            throw new IllegalArgumentException("Username and password cannot be changed here");
        }

        List<String> stringInterestList = request.getInterestList();
        List<Genre> interestList = this.getGenreListFromStringList(stringInterestList);

         /*
         * Since photos can be null (no photo uploaded) that means the URI can be null as well.
         * To avoid the client sending false data, photoURI has to be set to any value / null
         * according to the MultipartFile photo object
         *
         * That means:
         * - photo = null && photoURI = null -> photo is removed
         * - photo = null && photoURI = validString -> ignored
         * - photo = validFile && photoURI = null -> ignored
         * - photo = validFile && photoURI = validString -> photo is set
         * */

        MultipartFile photo = request.getPhoto();
        if(photo == null && photoURI != null || photo != null && photoURI == null) {
            request.setPhoto(null);
        }

        readerDetails.applyPatch(desiredVersion, request, photoURI, interestList, replica.getId());
        final ReaderDetails savedReader = readerRepo.save(readerDetails);
        readerEventsPublisher.sendReaderUpdated(savedReader);
        return savedReader;
    }


    @Override
    public Optional<ReaderDetails> findByUsername(final String username) {
        return this.readerRepo.findByUsernameWithAccount(username);
    }


    // The token of the reader is still valid for some time after the account is disabled
    private static void requireActiveMembership(ReaderDetails reader) {
        if (reader.getMembership().getStatus() != MembershipStatus.ACTIVE)
            throw new ConflictException("The membership of this reader is closed or being closed");
    }

    private List<Genre> getGenreListFromStringList(List<String> interestList) {
        if(interestList == null) {
            return null;
        }

        if(interestList.isEmpty()) {
            return new ArrayList<>();
        }

        genreRepo.lockForUse(interestList);
        List<Genre> genreList = new ArrayList<>();
        for(String interest : new LinkedHashSet<>(interestList)) {
            Optional<Genre> optGenre = genreRepo.findByString(interest);
            if(optGenre.isEmpty()) {
                throw new NotFoundException("Could not find genre with name " + interest);
            }

            genreList.add(optGenre.get());
        }

        return genreList;
    }

    @Override
    @Transactional
    public Optional<ReaderDetails> removeReaderPhoto(String readerNumber, long desiredVersion) {
        ReaderDetails readerDetails = readerRepo.findByReaderNumber(readerNumber)
                .orElseThrow(() -> new NotFoundException("Cannot find reader"));

        requireActiveMembership(readerDetails);

        String photoFile = readerDetails.getPhoto().getPhotoFile();
        readerDetails.removePhoto(desiredVersion, replica.getId());
        final ReaderDetails savedReader = readerRepo.save(readerDetails);
        photoRepository.deleteByPhotoFile(photoFile);
        readerEventsPublisher.sendReaderUpdated(savedReader);
        return Optional.of(savedReader);
    }
}
