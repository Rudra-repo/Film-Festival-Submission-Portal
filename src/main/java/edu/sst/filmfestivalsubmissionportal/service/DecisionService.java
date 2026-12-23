package edu.sst.filmfestivalsubmissionportal.service;

import edu.sst.filmfestivalsubmissionportal.dto.request.DecisionCreateRequest;
import edu.sst.filmfestivalsubmissionportal.dto.request.DecisionUpdateRequest;
import edu.sst.filmfestivalsubmissionportal.dto.response.DecisionResponse;
import edu.sst.filmfestivalsubmissionportal.entity.Decision;
import edu.sst.filmfestivalsubmissionportal.entity.FilmEntry;
import edu.sst.filmfestivalsubmissionportal.entity.JuryReview;
import edu.sst.filmfestivalsubmissionportal.entity.User;
import edu.sst.filmfestivalsubmissionportal.enums.DecisionPublicationStatus;
import edu.sst.filmfestivalsubmissionportal.enums.EntryStatus;
import edu.sst.filmfestivalsubmissionportal.exception.BadRequestException;
import edu.sst.filmfestivalsubmissionportal.exception.DuplicateResourceException;
import edu.sst.filmfestivalsubmissionportal.exception.InvalidStateTransitionException;
import edu.sst.filmfestivalsubmissionportal.exception.ResourceNotFoundException;
import edu.sst.filmfestivalsubmissionportal.repository.DecisionRepository;
import edu.sst.filmfestivalsubmissionportal.repository.FilmEntryRepository;
import edu.sst.filmfestivalsubmissionportal.repository.JuryReviewRepository;
import edu.sst.filmfestivalsubmissionportal.repository.UserRepository;
import edu.sst.filmfestivalsubmissionportal.security.CurrentUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DecisionService {

    private static final Set<EntryStatus> DECIDABLE_STATUSES = Set.of(
            EntryStatus.SUBMITTED,
            EntryStatus.SHORTLISTED
    );

    private final DecisionRepository decisionRepository;
    private final FilmEntryRepository filmEntryRepository;
    private final JuryReviewRepository juryReviewRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;
    private final CurrentUserService currentUserService;

    @Transactional
    public DecisionResponse create(DecisionCreateRequest request) {
        Long organizerId = currentUserService.requireCurrentUserId();
        User organizer = userRepository.findById(organizerId)
                .orElseThrow(() -> new ResourceNotFoundException("Organizer account not found with id: " + organizerId));

        // Global lock order: FilmEntry -> Decision -> JuryReview
        FilmEntry entry = filmEntryRepository.findByIdForUpdate(request.entryId())
                .orElseThrow(() -> new ResourceNotFoundException("Film entry not found with id: " + request.entryId()));

        if (!DECIDABLE_STATUSES.contains(entry.getStatus())) {
            throw new InvalidStateTransitionException(
                    "Decisions may only be recorded for SUBMITTED or SHORTLISTED entries; current status: "
                            + entry.getStatus()
            );
        }

        if (decisionRepository.findByEntry_IdForUpdate(entry.getId()).isPresent()) {
            throw new DuplicateResourceException("A final decision already exists for film entry id: " + entry.getId());
        }

        Decision decision = decisionRepository.save(
                Decision.builder()
                        .entry(entry)
                        .outcome(request.outcome())
                        .remarks(request.remarks())
                        .publicationStatus(DecisionPublicationStatus.DRAFT)
                        .decidedBy(organizer)
                        .build()
        );

        return toResponse(decision);
    }

    @Transactional
    public DecisionResponse update(Long id, DecisionUpdateRequest request) {
        // Resolve entryId without caching the Decision entity, then lock FilmEntry -> Decision.
        Long entryId = decisionRepository.findEntryIdById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Decision not found with id: " + id));
        filmEntryRepository.findByIdForUpdate(entryId)
                .orElseThrow(() -> new ResourceNotFoundException("Film entry not found with id: " + entryId));

        Decision decision = decisionRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Decision not found with id: " + id));
        if (decision.getPublicationStatus() == DecisionPublicationStatus.PUBLISHED) {
            throw new InvalidStateTransitionException("Published decisions cannot be modified");
        }

        decision.setOutcome(request.outcome());
        decision.setRemarks(request.remarks());

        return toResponse(decisionRepository.save(decision));
    }

    /**
     * Publishes a draft decision, locks all jury reviews for the entry, and creates
     * exactly one notification for the owning filmmaker within a single transaction.
     *
     * <p>Follows the global lock order ({@code FilmEntry -> Decision -> JuryReview}) using
     * pessimistic write locks so review creation, review updates, decision updates, and
     * concurrent publications are strictly serialized without deadlocks. Repeated
     * publication returns 409 Conflict without creating duplicate notifications.
     */
    @Transactional
    public DecisionResponse publish(Long id) {
        Long entryId = decisionRepository.findEntryIdById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Decision not found with id: " + id));
        FilmEntry entry = filmEntryRepository.findByIdForUpdate(entryId)
                .orElseThrow(() -> new ResourceNotFoundException("Film entry not found with id: " + entryId));

        Decision decision = decisionRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Decision not found with id: " + id));

        if (decision.getPublicationStatus() == DecisionPublicationStatus.PUBLISHED) {
            throw new InvalidStateTransitionException("Decision is already published");
        }
        if (decision.getOutcome() == null) {
            throw new BadRequestException("Decision outcome is required before publication");
        }

        User filmmakerUser = userRepository.findByProfile_Id(entry.getOwner().getId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No filmmaker user account is linked to profile id: " + entry.getOwner().getId()
                ));

        Instant now = Instant.now();
        decision.setPublicationStatus(DecisionPublicationStatus.PUBLISHED);
        decision.setPublishedAt(now);
        Decision saved = decisionRepository.save(decision);

        List<JuryReview> reviews = juryReviewRepository.findByAssignment_Entry_IdForUpdate(entry.getId());
        for (JuryReview review : reviews) {
            review.setLocked(true);
            review.setLockedAt(now);
        }
        juryReviewRepository.saveAll(reviews);

        notificationService.createDecisionPublishedNotification(filmmakerUser, saved);

        return toResponse(saved);
    }

    public DecisionResponse findById(Long id) {
        Decision decision = getDecisionOrThrow(id);
        enforceDecisionReadAccess(decision);
        return toResponse(decision);
    }

    public DecisionResponse findByEntryId(Long entryId) {
        if (!filmEntryRepository.existsById(entryId)) {
            throw new ResourceNotFoundException("Film entry not found with id: " + entryId);
        }
        Decision decision = decisionRepository.findByEntry_Id(entryId)
                .orElseThrow(() -> new ResourceNotFoundException("No decision found for film entry id: " + entryId));
        enforceDecisionReadAccess(decision);
        return toResponse(decision);
    }

    private Decision getDecisionOrThrow(Long id) {
        return decisionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Decision not found with id: " + id));
    }

    private void enforceDecisionReadAccess(Decision decision) {
        if (currentUserService.isOrganizer()) {
            return;
        }
        if (currentUserService.isFilmmaker()) {
            Long currentProfileId = currentUserService.requireCurrentProfileId();
            if (!decision.getEntry().getOwner().getId().equals(currentProfileId)) {
                throw new AccessDeniedException("You may only view decisions for your own film entries");
            }
            if (decision.getPublicationStatus() != DecisionPublicationStatus.PUBLISHED) {
                throw new AccessDeniedException("This decision has not been published yet");
            }
            return;
        }
        throw new AccessDeniedException("You do not have permission to view decisions");
    }

    private DecisionResponse toResponse(Decision decision) {
        return new DecisionResponse(
                decision.getId(),
                decision.getEntry().getId(),
                decision.getEntry().getTitle(),
                decision.getOutcome(),
                decision.getRemarks(),
                decision.getPublicationStatus(),
                decision.getCreatedAt(),
                decision.getUpdatedAt(),
                decision.getPublishedAt()
        );
    }
}
