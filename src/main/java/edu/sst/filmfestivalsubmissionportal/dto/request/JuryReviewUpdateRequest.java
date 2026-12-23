package edu.sst.filmfestivalsubmissionportal.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record JuryReviewUpdateRequest(
        @NotNull(message = "score is required")
        @Min(value = 1, message = "Score must be between 1 and 10")
        @Max(value = 10, message = "Score must be between 1 and 10")
        Integer score,

        @Size(max = 5000, message = "Notes must be at most 5000 characters")
        String notes
) {
}
