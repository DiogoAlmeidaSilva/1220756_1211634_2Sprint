package pt.psoft.g1.psoftg1.readermanagement.infrastructure.repositories.impl;

import org.springframework.data.jpa.repository.JpaRepository;
import pt.psoft.g1.psoftg1.readermanagement.model.ReaderBlock;
import pt.psoft.g1.psoftg1.readermanagement.repositories.ReaderBlockRepository;

public interface SpringDataReaderBlockRepository extends ReaderBlockRepository, JpaRepository<ReaderBlock, String> {
}
