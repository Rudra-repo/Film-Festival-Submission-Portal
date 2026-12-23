package edu.sst.filmfestivalsubmissionportal.repository;

import edu.sst.filmfestivalsubmissionportal.entity.JuryReview;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface JuryReviewRepository extends JpaRepository<JuryReview, Long> {

    Optional<JuryReview> findByAssignment_Id(Long assignmentId);

    boolean existsByAssignment_Id(Long assignmentId);

    List<JuryReview> findByAssignment_Entry_Id(Long entryId);

    List<JuryReview> findByAssignment_Entry_IdAndAssignment_Reviewer_Id(Long entryId, Long reviewerId);
}
