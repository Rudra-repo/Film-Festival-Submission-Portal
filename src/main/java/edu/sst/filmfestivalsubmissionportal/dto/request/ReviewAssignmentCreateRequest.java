package edu.sst.filmfestivalsubmissionportal.dto.request;

import jakarta.validation.constraints.NotNull;

public record ReviewAssignmentCreateRequest(
        @NotNull(message = "entryId is required")
        Long entryId,

        @NotNull(message = "reviewerId is required")
        Long reviewerId
) {
}
