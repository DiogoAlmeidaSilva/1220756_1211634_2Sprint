package pt.psoft.g1.psoftg1.readermanagement.repositories;

import pt.psoft.g1.psoftg1.readermanagement.model.ReaderBlock;

import java.util.List;

public interface ReaderBlockRepository {
    boolean existsById(String lendingNumber);

    List<ReaderBlock> findAll();

    ReaderBlock save(ReaderBlock block);
}
