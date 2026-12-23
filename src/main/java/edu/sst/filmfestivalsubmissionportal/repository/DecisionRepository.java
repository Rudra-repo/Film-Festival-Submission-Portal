package edu.sst.filmfestivalsubmissionportal.repository;

import edu.sst.filmfestivalsubmissionportal.entity.Decision;
import edu.sst.filmfestivalsubmissionportal.enums.DecisionPublicationStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface DecisionRepository extends JpaRepository<Decision, Long> {

    boolean existsByEntry_Id(Long entryId);

    boolean existsByEntry_IdAndPublicationStatus(Long entryId, DecisionPublicationStatus status);

    Optional<Decision> findByEntry_Id(Long entryId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT d FROM Decision d WHERE d.entry.id = :entryId")
    Optional<Decision> findByEntry_IdForUpdate(@Param("entryId") Long entryId);

    @Query("SELECT d.entry.id FROM Decision d WHERE d.id = :id")
    Optional<Long> findEntryIdById(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT d FROM Decision d WHERE d.id = :id")
    Optional<Decision> findByIdForUpdate(@Param("id") Long id);
}
