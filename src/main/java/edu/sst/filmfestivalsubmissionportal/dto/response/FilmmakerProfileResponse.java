package edu.sst.filmfestivalsubmissionportal.dto.response;

import java.util.Set;

public record FilmmakerProfileResponse(
        Long id,
        String name,
        String email,
        String bio,
        Set<String> tag
) {
}
