package pt.psoft.g1.psoftg1.readermanagement.services;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pt.psoft.g1.psoftg1.exceptions.NotFoundException;
import pt.psoft.g1.psoftg1.readermanagement.model.Reader;
import pt.psoft.g1.psoftg1.readermanagement.model.ReaderPhoto;
import pt.psoft.g1.psoftg1.readermanagement.repositories.ReaderPhotoRepository;
import pt.psoft.g1.psoftg1.readermanagement.repositories.ReaderRepository;
import pt.psoft.g1.psoftg1.shared.services.Page;

import java.util.List;
import java.util.Optional;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class ReaderService {
    private final ReaderRepository readerRepository;
    private final ReaderPhotoRepository photoRepository;

    public List<Reader> findAll() {
        return readerRepository.findAllByOrderByReaderNumber();
    }

    public Optional<Reader> findByReaderNumber(String readerNumber) {
        return readerRepository.findById(readerNumber);
    }

    public Optional<Reader> findByUsername(String username) {
        return readerRepository.findFirstByUsernameOrderByReaderNumber(username);
    }

    public List<Reader> findByPhoneNumber(String phoneNumber) {
        return readerRepository.findByPhoneNumberOrderByReaderNumber(phoneNumber);
    }

    public List<Reader> findByName(String name) {
        return readerRepository.findByFullNameContainsOrderByReaderNumber(name);
    }

    public Optional<byte[]> findPhoto(String readerNumber) {
        return photoRepository.findById(readerNumber).map(ReaderPhoto::getContent);
    }

    public List<Reader> search(Page page, SearchReadersQuery query) {
        final List<Reader> readers = readerRepository.search(page == null ? new Page() : page,
                query == null ? new SearchReadersQuery() : query);
        if (readers.isEmpty())
            throw new NotFoundException("No results match the search query");
        return readers;
    }
}
