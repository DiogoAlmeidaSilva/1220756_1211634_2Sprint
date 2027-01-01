package pt.psoft.g1.psoftg1.bootstrapping;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import pt.psoft.g1.psoftg1.readermanagement.model.ReaderDetails;
import pt.psoft.g1.psoftg1.readermanagement.repositories.ReaderRepository;

import java.time.LocalDate;

/**
 * Creates the reader that lms-authN+users also bootstraps. Books are copied from lms-books.
 */
@Component
@RequiredArgsConstructor
@Profile("bootstrap")
@Order(2)
public class Bootstrapper implements CommandLineRunner {
    private final ReaderRepository readerRepository;

    @Override
    @Transactional
    public void run(final String... args) {
        final String username = "manuel@gmail.com";
        final String readerNumber = LocalDate.now().getYear() + "/1";
        if (readerRepository.findByUsername(username).isEmpty()
                && readerRepository.findByReaderNumber(readerNumber).isEmpty())
            readerRepository.save(new ReaderDetails(readerNumber, username));
    }
}
