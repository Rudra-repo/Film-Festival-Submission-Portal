package edu.sst.filmfestivalsubmissionportal.dto.response;

import edu.sst.filmfestivalsubmissionportal.enums.UserRole;

public record UserResponse(
        Long id,
        String email,
        UserRole role,
        Long profileId,
        boolean enabled
) {
}
