package edu.sst.filmfestivalsubmissionportal.repository;

import edu.sst.filmfestivalsubmissionportal.entity.JuryReview;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface JuryReviewRepository extends JpaRepository<JuryReview, Long> {

    @Query("SELECT r.assignment.entry.id FROM JuryReview r WHERE r.id = :id")
    Optional<Long> findEntryIdById(@Param("id") Long id);

    Optional<JuryReview> findByAssignment_Id(Long assignmentId);

    boolean existsByAssignment_Id(Long assignmentId);

    List<JuryReview> findByAssignment_Entry_Id(Long entryId);

    List<JuryReview> findByAssignment_Entry_IdAndAssignment_Reviewer_Id(Long entryId, Long reviewerId);
}
