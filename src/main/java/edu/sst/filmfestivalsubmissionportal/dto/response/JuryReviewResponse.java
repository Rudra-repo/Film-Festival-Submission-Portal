package edu.sst.filmfestivalsubmissionportal.dto.response;

import java.time.Instant;

public record JuryReviewResponse(
        Long id,
        Long assignmentId,
        Long entryId,
        String entryTitle,
        Long reviewerId,
        String reviewerEmail,
        Integer score,
        String notes,
        boolean locked,
        Instant lockedAt,
        Instant createdAt,
        Instant updatedAt
) {
}
