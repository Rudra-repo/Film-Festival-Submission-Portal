package edu.sst.filmfestivalsubmissionportal.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.Set;

/**
 * Partial update request for {@code FilmEntry}.
 *
 * <p>PATCH policy:
 * <ul>
 *   <li>Omitted or {@code null} fields are left unchanged.</li>
 *   <li>Empty string {@code ""} clears optional text fields ({@code synopsis}, {@code screeningUrl}, {@code posterUrl}).</li>
 *   <li>Empty collection {@code []} clears {@code tag}.</li>
 *   <li>Required field {@code title} cannot be blank/empty.</li>
 *   <li>When {@code ownerId} or {@code festivalId} is provided, the referenced record must exist.</li>
 * </ul>
 */
public record FilmEntryPatchRequest(
        @Size(max = 255, message = "Title must be at most 255 characters")
        String title,

        String synopsis,

        Set<@NotBlank(message = "Tag value must not be blank")
            @Size(max = 100, message = "Tag must be at most 100 characters") String> tag,

        Long ownerId,

        Long festivalId,

        @Size(max = 1024, message = "screeningUrl must be at most 1024 characters")
        String screeningUrl,

        @Size(max = 1024, message = "posterUrl must be at most 1024 characters")
        String posterUrl
) {
    /** Convenience constructor preserving Phase 2 (Lab 02) signature. */
    public FilmEntryPatchRequest(String title, String synopsis, Set<String> tag, Long ownerId) {
        this(title, synopsis, tag, ownerId, null, null, null);
    }
}
