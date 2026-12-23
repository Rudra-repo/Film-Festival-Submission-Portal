package edu.sst.filmfestivalsubmissionportal.service;

import edu.sst.filmfestivalsubmissionportal.dto.response.MarkAllReadResponse;
import edu.sst.filmfestivalsubmissionportal.dto.response.NotificationResponse;
import edu.sst.filmfestivalsubmissionportal.entity.Decision;
import edu.sst.filmfestivalsubmissionportal.entity.Notification;
import edu.sst.filmfestivalsubmissionportal.entity.User;
import edu.sst.filmfestivalsubmissionportal.enums.DecisionOutcome;
import edu.sst.filmfestivalsubmissionportal.enums.NotificationType;
import edu.sst.filmfestivalsubmissionportal.exception.DuplicateResourceException;
import edu.sst.filmfestivalsubmissionportal.exception.ResourceNotFoundException;
import edu.sst.filmfestivalsubmissionportal.repository.NotificationRepository;
import edu.sst.filmfestivalsubmissionportal.security.CurrentUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final CurrentUserService currentUserService;

    /**
     * Must join the caller's transaction so publication and notification creation
     * commit or roll back atomically.
     */
    @Transactional
    public Notification createDecisionPublishedNotification(User recipient, Decision decision) {
        if (notificationRepository.existsByDecision_IdAndRecipient_Id(decision.getId(), recipient.getId())) {
            throw new DuplicateResourceException("Notification already exists for this decision and recipient");
        }

        String entryTitle = decision.getEntry().getTitle();
        String title = decision.getOutcome() == DecisionOutcome.SELECTED
                ? "Film Selected: " + entryTitle
                : "Submission Decision: " + entryTitle;
        String message = decision.getOutcome() == DecisionOutcome.SELECTED
                ? "Congratulations! Your film \"" + entryTitle + "\" has been selected."
                : "A final decision has been published for your film \"" + entryTitle + "\": DECLINED.";

        Notification notification = Notification.builder()
                .recipient(recipient)
                .decision(decision)
                .type(NotificationType.DECISION_PUBLISHED)
                .title(title)
                .message(message)
                .read(false)
                .build();

        return notificationRepository.save(notification);
    }

    public List<NotificationResponse> findMyNotifications() {
        Long recipientId = currentUserService.requireCurrentUserId();
        return notificationRepository.findByRecipient_IdOrderByCreatedAtDesc(recipientId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    public List<NotificationResponse> findMyUnreadNotifications() {
        Long recipientId = currentUserService.requireCurrentUserId();
        return notificationRepository.findByRecipient_IdAndReadFalseOrderByCreatedAtDesc(recipientId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public NotificationResponse markAsRead(Long id) {
        Long currentUserId = currentUserService.requireCurrentUserId();
        Notification notification = notificationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Notification not found with id: " + id));

        if (!notification.getRecipient().getId().equals(currentUserId)) {
            throw new AccessDeniedException("You may only update your own notifications");
        }

        if (!notification.isRead()) {
            notification.setRead(true);
            notification.setReadAt(Instant.now());
            notification = notificationRepository.save(notification);
        }

        return toResponse(notification);
    }

    @Transactional
    public MarkAllReadResponse markAllAsRead() {
        Long currentUserId = currentUserService.requireCurrentUserId();
        int updated = notificationRepository.markAllReadForRecipient(currentUserId, Instant.now());
        return new MarkAllReadResponse(updated);
    }

    private NotificationResponse toResponse(Notification notification) {
        Decision decision = notification.getDecision();
        return new NotificationResponse(
                notification.getId(),
                decision.getId(),
                decision.getEntry().getId(),
                notification.getType(),
                notification.getTitle(),
                notification.getMessage(),
                notification.isRead(),
                notification.getCreatedAt(),
                notification.getReadAt()
        );
    }
}
