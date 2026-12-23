package edu.sst.filmfestivalsubmissionportal.dto.response;

public record AuthResponse(
        String accessToken,
        String tokenType,
        long expiresInMs,
        UserResponse user
) {
}
