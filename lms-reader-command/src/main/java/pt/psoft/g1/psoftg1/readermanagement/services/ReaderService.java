package pt.psoft.g1.psoftg1.readermanagement.services;

import java.util.Optional;

import pt.psoft.g1.psoftg1.readermanagement.model.ReaderDetails;

/**
 *
 */
public interface ReaderService {
    ReaderDetails create(CreateReaderRequest request, String photoURI);
    ReaderDetails update(String username, UpdateReaderRequest request, long desireVersion, String photoURI);
    Optional<ReaderDetails> findByUsername(final String username);
    Optional<ReaderDetails> removeReaderPhoto(String readerNumber, long desiredVersion);
}
