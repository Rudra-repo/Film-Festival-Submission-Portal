package edu.sst.filmfestivalsubmissionportal.service;

import edu.sst.filmfestivalsubmissionportal.dto.request.ReviewAssignmentCreateRequest;
import edu.sst.filmfestivalsubmissionportal.dto.response.ReviewAssignmentResponse;
import edu.sst.filmfestivalsubmissionportal.entity.FilmEntry;
import edu.sst.filmfestivalsubmissionportal.entity.ReviewAssignment;
import edu.sst.filmfestivalsubmissionportal.entity.User;
import edu.sst.filmfestivalsubmissionportal.enums.AssignmentStatus;
import edu.sst.filmfestivalsubmissionportal.enums.DecisionPublicationStatus;
import edu.sst.filmfestivalsubmissionportal.enums.EntryStatus;
import edu.sst.filmfestivalsubmissionportal.enums.UserRole;
import edu.sst.filmfestivalsubmissionportal.exception.BadRequestException;
import edu.sst.filmfestivalsubmissionportal.exception.DuplicateResourceException;
import edu.sst.filmfestivalsubmissionportal.exception.InvalidStateTransitionException;
import edu.sst.filmfestivalsubmissionportal.exception.ResourceNotFoundException;
import edu.sst.filmfestivalsubmissionportal.repository.DecisionRepository;
import edu.sst.filmfestivalsubmissionportal.repository.FilmEntryRepository;
import edu.sst.filmfestivalsubmissionportal.repository.ReviewAssignmentRepository;
import edu.sst.filmfestivalsubmissionportal.repository.UserRepository;
import edu.sst.filmfestivalsubmissionportal.security.CurrentUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReviewAssignmentService {

    private static final Set<EntryStatus> ASSIGNABLE_STATUSES = Set.of(
            EntryStatus.SUBMITTED,
            EntryStatus.SHORTLISTED
    );

    private final ReviewAssignmentRepository reviewAssignmentRepository;
    private final FilmEntryRepository filmEntryRepository;
    private final DecisionRepository decisionRepository;
    private final UserRepository userRepository;
    private final CurrentUserService currentUserService;

    @Transactional
    public ReviewAssignmentResponse create(ReviewAssignmentCreateRequest request) {
        // Global lock order: lock FilmEntry before checking published status or creating assignment.
        FilmEntry entry = filmEntryRepository.findByIdForUpdate(request.entryId())
                .orElseThrow(() -> new ResourceNotFoundException("Film entry not found with id: " + request.entryId()));

        if (!ASSIGNABLE_STATUSES.contains(entry.getStatus())) {
            throw new InvalidStateTransitionException(
                    "Only SUBMITTED or SHORTLISTED entries can be assigned for review; current status: "
                            + entry.getStatus()
            );
        }

        if (decisionRepository.findByEntry_IdForUpdate(entry.getId())
                .filter(d -> d.getPublicationStatus() == DecisionPublicationStatus.PUBLISHED)
                .isPresent()) {
            throw new InvalidStateTransitionException(
                    "Cannot assign a reviewer after the entry's final decision has been published"
            );
        }

        User reviewer = userRepository.findById(request.reviewerId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + request.reviewerId()));

        if (reviewer.getRole() != UserRole.REVIEWER) {
            throw new BadRequestException("Assigned user must have the REVIEWER role");
        }
        if (!reviewer.isEnabled()) {
            throw new BadRequestException("Assigned reviewer account is disabled");
        }

        if (reviewAssignmentRepository.existsByEntry_IdAndReviewer_Id(entry.getId(), reviewer.getId())) {
            throw new DuplicateResourceException("Reviewer is already assigned to this film entry");
        }

        ReviewAssignment assignment = reviewAssignmentRepository.save(
                ReviewAssignment.builder()
                        .entry(entry)
                        .reviewer(reviewer)
                        .status(AssignmentStatus.ASSIGNED)
                        .build()
        );

        return toResponse(assignment);
    }

    public List<ReviewAssignmentResponse> findAll() {
        return reviewAssignmentRepository.findAll()
                .stream()
                .map(this::toResponse)
                .toList();
    }

    public ReviewAssignmentResponse findById(Long id) {
        ReviewAssignment assignment = getAssignmentOrThrow(id);
        enforceAssignmentReadAccess(assignment);
        return toResponse(assignment);
    }

    public List<ReviewAssignmentResponse> findMine() {
        Long reviewerId = currentUserService.requireCurrentUserId();
        return reviewAssignmentRepository.findByReviewer_Id(reviewerId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    public List<ReviewAssignmentResponse> findByEntryId(Long entryId) {
        if (!filmEntryRepository.existsById(entryId)) {
            throw new ResourceNotFoundException("Film entry not found with id: " + entryId);
        }
        return reviewAssignmentRepository.findByEntry_Id(entryId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    private ReviewAssignment getAssignmentOrThrow(Long id) {
        return reviewAssignmentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Review assignment not found with id: " + id));
    }

    private void enforceAssignmentReadAccess(ReviewAssignment assignment) {
        if (currentUserService.isOrganizer()) {
            return;
        }
        if (currentUserService.isReviewer()) {
            Long currentUserId = currentUserService.requireCurrentUserId();
            if (!assignment.getReviewer().getId().equals(currentUserId)) {
                throw new AccessDeniedException("You may only view your own review assignments");
            }
            return;
        }
        throw new AccessDeniedException("You do not have permission to view review assignments");
    }

    private ReviewAssignmentResponse toResponse(ReviewAssignment assignment) {
        FilmEntry entry = assignment.getEntry();
        User reviewer = assignment.getReviewer();
        return new ReviewAssignmentResponse(
                assignment.getId(),
                entry.getId(),
                entry.getTitle(),
                entry.getStatus(),
                entry.getScreeningUrl(),
                reviewer.getId(),
                reviewer.getEmail(),
                assignment.getStatus(),
                assignment.getAssignedAt()
        );
    }
}
