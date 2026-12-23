package edu.sst.filmfestivalsubmissionportal.repository;

import edu.sst.filmfestivalsubmissionportal.entity.ReviewAssignment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ReviewAssignmentRepository extends JpaRepository<ReviewAssignment, Long> {

    @Query("SELECT a.entry.id FROM ReviewAssignment a WHERE a.id = :id")
    Optional<Long> findEntryIdById(@Param("id") Long id);

    boolean existsByEntry_IdAndReviewer_Id(Long entryId, Long reviewerId);

    List<ReviewAssignment> findByReviewer_Id(Long reviewerId);

    List<ReviewAssignment> findByEntry_Id(Long entryId);
}
