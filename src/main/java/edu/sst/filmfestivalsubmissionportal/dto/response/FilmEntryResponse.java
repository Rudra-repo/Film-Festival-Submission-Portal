package edu.sst.filmfestivalsubmissionportal.dto.response;

import edu.sst.filmfestivalsubmissionportal.enums.EntryStatus;

import java.time.Instant;
import java.util.Set;

public record FilmEntryResponse(
        Long id,
        String title,
        String synopsis,
        Set<String> tag,
        Long ownerId,
        String ownerName,
        Instant createdAt,
        Long festivalId,
        String festivalName,
        String screeningUrl,
        String posterUrl,
        EntryStatus status,
        Instant submittedAt
) {
}
