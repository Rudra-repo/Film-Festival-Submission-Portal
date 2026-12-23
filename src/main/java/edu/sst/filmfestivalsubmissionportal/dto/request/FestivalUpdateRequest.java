package edu.sst.filmfestivalsubmissionportal.dto.request;

import edu.sst.filmfestivalsubmissionportal.enums.FestivalStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.time.LocalDate;

public record FestivalUpdateRequest(
        @NotBlank(message = "Name is required")
        @Size(max = 255, message = "Name must be at most 255 characters")
        String name,

        String description,

        @NotNull(message = "submissionDeadline is required")
        Instant submissionDeadline,

        @NotNull(message = "startDate is required")
        LocalDate startDate,

        @NotNull(message = "endDate is required")
        LocalDate endDate,

        @NotNull(message = "status is required")
        FestivalStatus status
) {
}
