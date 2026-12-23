package edu.sst.filmfestivalsubmissionportal.dto.response;

import edu.sst.filmfestivalsubmissionportal.enums.FestivalStatus;

import java.time.Instant;
import java.time.LocalDate;

public record FestivalResponse(
        Long id,
        String name,
        String description,
        Instant submissionDeadline,
        LocalDate startDate,
        LocalDate endDate,
        FestivalStatus status,
        Instant createdAt
) {
}
