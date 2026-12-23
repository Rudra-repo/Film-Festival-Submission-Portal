package edu.sst.filmfestivalsubmissionportal.service;

import edu.sst.filmfestivalsubmissionportal.dto.request.JuryReviewCreateRequest;
import edu.sst.filmfestivalsubmissionportal.dto.request.JuryReviewUpdateRequest;
import edu.sst.filmfestivalsubmissionportal.dto.response.JuryReviewResponse;
import edu.sst.filmfestivalsubmissionportal.entity.FilmEntry;
import edu.sst.filmfestivalsubmissionportal.entity.JuryReview;
import edu.sst.filmfestivalsubmissionportal.entity.ReviewAssignment;
import edu.sst.filmfestivalsubmissionportal.entity.User;
import edu.sst.filmfestivalsubmissionportal.enums.AssignmentStatus;
import edu.sst.filmfestivalsubmissionportal.enums.DecisionPublicationStatus;
import edu.sst.filmfestivalsubmissionportal.exception.DuplicateResourceException;
import edu.sst.filmfestivalsubmissionportal.exception.InvalidStateTransitionException;
import edu.sst.filmfestivalsubmissionportal.exception.ResourceNotFoundException;
import edu.sst.filmfestivalsubmissionportal.repository.DecisionRepository;
import edu.sst.filmfestivalsubmissionportal.repository.FilmEntryRepository;
import edu.sst.filmfestivalsubmissionportal.repository.JuryReviewRepository;
import edu.sst.filmfestivalsubmissionportal.repository.ReviewAssignmentRepository;
import edu.sst.filmfestivalsubmissionportal.security.CurrentUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class JuryReviewService {

    private final JuryReviewRepository juryReviewRepository;
    private final ReviewAssignmentRepository reviewAssignmentRepository;
    private final FilmEntryRepository filmEntryRepository;
    private final DecisionRepository decisionRepository;
    private final CurrentUserService currentUserService;

    @Transactional
    public JuryReviewResponse create(JuryReviewCreateRequest request) {
        Long currentUserId = currentUserService.requireCurrentUserId();

        // Global lock order: acquire FilmEntry lock BEFORE checking publication status or creating review.
        Long entryId = reviewAssignmentRepository.findEntryIdById(request.assignmentId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Review assignment not found with id: " + request.assignmentId()
                ));
        filmEntryRepository.findByIdForUpdate(entryId)
                .orElseThrow(() -> new ResourceNotFoundException("Film entry not found with id: " + entryId));

        ReviewAssignment assignment = reviewAssignmentRepository.findById(request.assignmentId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Review assignment not found with id: " + request.assignmentId()
                ));

        if (!assignment.getReviewer().getId().equals(currentUserId)) {
            throw new AccessDeniedException("You may only submit reviews for your own assignments");
        }

        // Use locking (current) reads after acquiring FilmEntry lock to avoid stale
        // REPEATABLE READ snapshots on MySQL 8.4 InnoDB.
        if (decisionRepository.findByEntry_IdForUpdate(entryId)
                .filter(d -> d.getPublicationStatus() == DecisionPublicationStatus.PUBLISHED)
                .isPresent()) {
            throw new InvalidStateTransitionException(
                    "Cannot submit a review after the entry's final decision has been published"
            );
        }

        if (juryReviewRepository.findByAssignment_IdForUpdate(assignment.getId()).isPresent()) {
            throw new DuplicateResourceException(
                    "A review already exists for this assignment; use PUT /api/reviews/{id} to update it"
            );
        }

        JuryReview review = juryReviewRepository.save(
                JuryReview.builder()
                        .assignment(assignment)
                        .score(request.score())
                        .notes(request.notes())
                        .build()
        );

        assignment.setStatus(AssignmentStatus.COMPLETED);
        reviewAssignmentRepository.save(assignment);

        return toResponse(review);
    }

    @Transactional
    public JuryReviewResponse update(Long id, JuryReviewUpdateRequest request) {
        Long currentUserId = currentUserService.requireCurrentUserId();

        // Global lock order: acquire FilmEntry lock BEFORE reading/modifying JuryReview.
        Long entryId = juryReviewRepository.findEntryIdById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Jury review not found with id: " + id));
        filmEntryRepository.findByIdForUpdate(entryId)
                .orElseThrow(() -> new ResourceNotFoundException("Film entry not found with id: " + entryId));

        // Use locking (current) reads after acquiring FilmEntry lock to avoid stale
        // REPEATABLE READ snapshots on MySQL 8.4 InnoDB.
        boolean decisionPublished = decisionRepository.findByEntry_IdForUpdate(entryId)
                .filter(d -> d.getPublicationStatus() == DecisionPublicationStatus.PUBLISHED)
                .isPresent();

        JuryReview review = juryReviewRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Jury review not found with id: " + id));

        if (!review.getAssignment().getReviewer().getId().equals(currentUserId)) {
            throw new AccessDeniedException("You may only update your own jury reviews");
        }

        if (review.isLocked() || decisionPublished) {
            throw new InvalidStateTransitionException(
                    "Cannot modify a jury review after the final decision has been published"
            );
        }

        review.setScore(request.score());
        review.setNotes(request.notes());

        return toResponse(juryReviewRepository.save(review));
    }

    public JuryReviewResponse findById(Long id) {
        JuryReview review = getReviewOrThrow(id);
        enforceReviewReadAccess(review.getAssignment());
        return toResponse(review);
    }

    public JuryReviewResponse findByAssignmentId(Long assignmentId) {
        ReviewAssignment assignment = reviewAssignmentRepository.findById(assignmentId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Review assignment not found with id: " + assignmentId
                ));
        enforceReviewReadAccess(assignment);

        JuryReview review = juryReviewRepository.findByAssignment_Id(assignmentId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No review submitted yet for assignment id: " + assignmentId
                ));
        return toResponse(review);
    }

    public List<JuryReviewResponse> findByEntryId(Long entryId) {
        if (currentUserService.isOrganizer()) {
            if (!filmEntryRepository.existsById(entryId)) {
                throw new ResourceNotFoundException("Film entry not found with id: " + entryId);
            }
            return juryReviewRepository.findByAssignment_Entry_Id(entryId)
                    .stream()
                    .map(this::toResponse)
                    .toList();
        }
        if (currentUserService.isReviewer()) {
            Long currentUserId = currentUserService.requireCurrentUserId();
            if (!reviewAssignmentRepository.existsByEntry_IdAndReviewer_Id(entryId, currentUserId)) {
                throw new AccessDeniedException("You are not assigned to review this film entry");
            }
            return juryReviewRepository
                    .findByAssignment_Entry_IdAndAssignment_Reviewer_Id(entryId, currentUserId)
                    .stream()
                    .map(this::toResponse)
                    .toList();
        }
        throw new AccessDeniedException("You do not have permission to view jury reviews");
    }

    private JuryReview getReviewOrThrow(Long id) {
        return juryReviewRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Jury review not found with id: " + id));
    }

    private void enforceReviewReadAccess(ReviewAssignment assignment) {
        if (currentUserService.isOrganizer()) {
            return;
        }
        if (currentUserService.isReviewer()) {
            Long currentUserId = currentUserService.requireCurrentUserId();
            if (!assignment.getReviewer().getId().equals(currentUserId)) {
                throw new AccessDeniedException("You may only view your own jury reviews");
            }
            return;
        }
        throw new AccessDeniedException("You do not have permission to view jury reviews");
    }

    private JuryReviewResponse toResponse(JuryReview review) {
        ReviewAssignment assignment = review.getAssignment();
        FilmEntry entry = assignment.getEntry();
        User reviewer = assignment.getReviewer();
        return new JuryReviewResponse(
                review.getId(),
                assignment.getId(),
                entry.getId(),
                entry.getTitle(),
                reviewer.getId(),
                reviewer.getEmail(),
                review.getScore(),
                review.getNotes(),
                review.isLocked(),
                review.getLockedAt(),
                review.getCreatedAt(),
                review.getUpdatedAt()
        );
    }
}
