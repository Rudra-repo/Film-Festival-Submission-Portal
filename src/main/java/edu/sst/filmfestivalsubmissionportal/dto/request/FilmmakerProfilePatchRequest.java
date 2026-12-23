package edu.sst.filmfestivalsubmissionportal.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.Set;

/**
 * Partial update request for {@code FilmmakerProfile}.
 *
 * <p>PATCH policy:
 * <ul>
 *   <li>Omitted or {@code null} fields are left unchanged.</li>
 *   <li>Empty string {@code ""} clears optional text field {@code bio}.</li>
 *   <li>Empty collection {@code []} clears {@code tag}.</li>
 *   <li>Required fields ({@code name}, {@code email}) cannot be blank/empty.</li>
 * </ul>
 */
public record FilmmakerProfilePatchRequest(
        @Size(max = 255, message = "Name must be at most 255 characters")
        String name,

        @Email(message = "Email must be a valid email address")
        @Size(max = 255, message = "Email must be at most 255 characters")
        String email,

        String bio,

        Set<@NotBlank(message = "Tag value must not be blank")
            @Size(max = 100, message = "Tag must be at most 100 characters") String> tag
) {
}
