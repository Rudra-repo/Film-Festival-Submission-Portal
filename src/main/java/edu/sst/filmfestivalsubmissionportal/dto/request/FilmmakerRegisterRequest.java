package edu.sst.filmfestivalsubmissionportal.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.Set;

/**
 * Public filmmaker self-registration request.
 * Role is intentionally absent so callers can never self-assign privileged roles.
 */
public record FilmmakerRegisterRequest(
        @NotBlank(message = "Name is required")
        @Size(max = 255, message = "Name must be at most 255 characters")
        String name,

        @NotBlank(message = "Email is required")
        @Email(message = "Email must be a valid email address")
        @Size(max = 255, message = "Email must be at most 255 characters")
        String email,

        @NotBlank(message = "Password is required")
        @Size(min = 8, max = 72, message = "Password must be between 8 and 72 characters")
        String password,

        String bio,

        Set<@NotBlank(message = "Tag value must not be blank")
            @Size(max = 100, message = "Tag must be at most 100 characters") String> tags
) {
}
