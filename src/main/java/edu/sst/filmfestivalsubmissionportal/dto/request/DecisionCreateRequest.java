package edu.sst.filmfestivalsubmissionportal.dto.request;

import edu.sst.filmfestivalsubmissionportal.enums.DecisionOutcome;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Organizer identity and initial DRAFT publication status are always derived server-side.
 */
public record DecisionCreateRequest(
        @NotNull(message = "entryId is required")
        Long entryId,

        @NotNull(message = "outcome is required")
        DecisionOutcome outcome,

        @Size(max = 5000, message = "Remarks must be at most 5000 characters")
        String remarks
) {
}
