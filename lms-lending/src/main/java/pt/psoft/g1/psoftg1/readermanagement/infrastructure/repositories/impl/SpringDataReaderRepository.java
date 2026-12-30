package pt.psoft.g1.psoftg1.readermanagement.infrastructure.repositories.impl;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.CrudRepository;
import org.springframework.data.repository.query.Param;
import pt.psoft.g1.psoftg1.readermanagement.model.ReaderDetails;
import pt.psoft.g1.psoftg1.readermanagement.repositories.ReaderRepository;

import java.util.List;

public interface SpringDataReaderRepository extends ReaderRepository, CrudRepository<ReaderDetails, Long> {

    @Override
    @Query("SELECT r FROM ReaderDetails r WHERE r.readerNumber > :readerNumber ORDER BY r.readerNumber")
    List<ReaderDetails> findAllAfter(@Param("readerNumber") String readerNumber, Pageable limit);
}
