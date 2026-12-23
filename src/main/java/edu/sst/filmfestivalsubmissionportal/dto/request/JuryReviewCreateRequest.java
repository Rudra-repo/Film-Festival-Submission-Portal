package edu.sst.filmfestivalsubmissionportal.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Reviewer identity is always derived from the authenticated JWT, never from this DTO.
 */
public record JuryReviewCreateRequest(
        @NotNull(message = "assignmentId is required")
        Long assignmentId,

        @NotNull(message = "score is required")
        @Min(value = 1, message = "Score must be between 1 and 10")
        @Max(value = 10, message = "Score must be between 1 and 10")
        Integer score,

        @Size(max = 5000, message = "Notes must be at most 5000 characters")
        String notes
) {
}
