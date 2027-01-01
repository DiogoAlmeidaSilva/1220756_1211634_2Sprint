package pt.psoft.g1.psoftg1.readermanagement.services;

import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pt.psoft.g1.psoftg1.readermanagement.publishers.ReaderEventsPublisher;
import pt.psoft.g1.psoftg1.readermanagement.repositories.ReaderRepository;
import pt.psoft.g1.psoftg1.shared.services.FileStorageService;

/**
 * Ends the registration of a reader with the answer of lms-authN+users-command. Every replica receives the answers, but
 * only the one that created the reader has it pending. The others, and repeated answers, find nothing to do.
 */
@Service
@RequiredArgsConstructor
public class ReaderAccountService {
    private static final Logger LOGGER = LoggerFactory.getLogger(ReaderAccountService.class);

    private final ReaderRepository readerRepository;
    private final ReaderEventsPublisher readerEventsPublisher;
    private final FileStorageService fileStorageService;

    @Transactional
    public void confirm(Long accountId) {
        readerRepository.findByPendingAccountId(accountId).ifPresent(reader -> {
            reader.confirmAccount();
            readerEventsPublisher.sendReaderCreated(readerRepository.save(reader));
        });
    }

    @Transactional
    public void reject(Long accountId, String reason) {
        readerRepository.findByPendingAccountId(accountId).ifPresent(reader -> {
            LOGGER.warn("Reader {} removed, because its account was rejected: {}", reader.getReaderNumber(), reason);
            readerRepository.delete(reader);
            if (reader.getPhoto() != null)
                fileStorageService.deleteFileIfExists(reader.getPhoto().getPhotoFile());
        });
    }
}
