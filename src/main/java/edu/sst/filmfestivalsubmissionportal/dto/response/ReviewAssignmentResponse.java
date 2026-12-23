package edu.sst.filmfestivalsubmissionportal.dto.response;

import edu.sst.filmfestivalsubmissionportal.enums.AssignmentStatus;
import edu.sst.filmfestivalsubmissionportal.enums.EntryStatus;

import java.time.Instant;

public record ReviewAssignmentResponse(
        Long id,
        Long entryId,
        String entryTitle,
        EntryStatus entryStatus,
        String screeningUrl,
        Long reviewerId,
        String reviewerEmail,
        AssignmentStatus status,
        Instant assignedAt
) {
}
