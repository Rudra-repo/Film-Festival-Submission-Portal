package edu.sst.filmfestivalsubmissionportal.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.Set;

public record FilmmakerProfileReplaceRequest(
        @NotBlank(message = "Name is required")
        @Size(max = 255, message = "Name must be at most 255 characters")
        String name,

        @NotBlank(message = "Email is required")
        @Email(message = "Email must be a valid email address")
        @Size(max = 255, message = "Email must be at most 255 characters")
        String email,

        String bio,

        Set<@NotBlank(message = "Tag value must not be blank")
            @Size(max = 100, message = "Tag must be at most 100 characters") String> tag
) {
}
