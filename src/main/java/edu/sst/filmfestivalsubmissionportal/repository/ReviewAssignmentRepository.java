package edu.sst.filmfestivalsubmissionportal.repository;

import edu.sst.filmfestivalsubmissionportal.entity.ReviewAssignment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ReviewAssignmentRepository extends JpaRepository<ReviewAssignment, Long> {

    boolean existsByEntry_IdAndReviewer_Id(Long entryId, Long reviewerId);

    List<ReviewAssignment> findByReviewer_Id(Long reviewerId);

    List<ReviewAssignment> findByEntry_Id(Long entryId);
}
