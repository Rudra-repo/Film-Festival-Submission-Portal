package edu.sst.filmfestivalsubmissionportal.dto.response;

import edu.sst.filmfestivalsubmissionportal.enums.DecisionOutcome;
import edu.sst.filmfestivalsubmissionportal.enums.DecisionPublicationStatus;

import java.time.Instant;

/**
 * Deliberately excludes internal jury scores/notes and organizer email so responses
 * are safe to expose to the owning filmmaker once published.
 */
public record DecisionResponse(
        Long id,
        Long entryId,
        String entryTitle,
        DecisionOutcome outcome,
        String remarks,
        DecisionPublicationStatus publicationStatus,
        Instant createdAt,
        Instant updatedAt,
        Instant publishedAt
) {
}
