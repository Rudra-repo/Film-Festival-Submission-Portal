package edu.sst.filmfestivalsubmissionportal.dto.response;

import edu.sst.filmfestivalsubmissionportal.enums.NotificationType;

import java.time.Instant;

public record NotificationResponse(
        Long id,
        Long decisionId,
        Long entryId,
        NotificationType type,
        String title,
        String message,
        boolean read,
        Instant createdAt,
        Instant readAt
) {
}
