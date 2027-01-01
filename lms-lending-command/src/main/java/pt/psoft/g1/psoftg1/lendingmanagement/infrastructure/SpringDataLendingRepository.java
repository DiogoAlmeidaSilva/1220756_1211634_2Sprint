package pt.psoft.g1.psoftg1.lendingmanagement.infrastructure;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pt.psoft.g1.psoftg1.lendingmanagement.model.Lending;
import pt.psoft.g1.psoftg1.lendingmanagement.repositories.LendingRepository;

import java.util.*;

public interface SpringDataLendingRepository extends LendingRepository, JpaRepository<Lending, Long> {
    @Override
    @Query("SELECT l " +
            "FROM Lending l " +
            "WHERE l.lendingNumber.lendingNumber = :lendingNumber")
    Optional<Lending> findByLendingNumber(String lendingNumber);

    @Override
    @Query("SELECT l " +
            "FROM Lending l " +
                "JOIN ReaderDetails r ON l.readerDetails.pk = r.pk " +
            "WHERE r.readerNumber = :readerNumber " +
                "AND l.status = pt.psoft.g1.psoftg1.lendingmanagement.model.LendingStatus.ACTIVE")
    List<Lending> listOutstandingByReaderNumber(@Param("readerNumber") String readerNumber);

    @Override
    @Query("SELECT l FROM Lending l WHERE l.lendingNumber.lendingNumber > :lendingNumber " +
            "ORDER BY l.lendingNumber.lendingNumber")
    List<Lending> findAllAfter(@Param("lendingNumber") String lendingNumber, Pageable limit);

    @Override
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE Lending l SET l.version = :version WHERE l.lendingNumber.lendingNumber = :lendingNumber")
    void overwriteVersion(@Param("lendingNumber") String lendingNumber, @Param("version") Long version);

}
