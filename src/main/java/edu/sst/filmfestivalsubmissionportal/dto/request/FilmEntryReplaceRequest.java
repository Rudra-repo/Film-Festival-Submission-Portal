package edu.sst.filmfestivalsubmissionportal.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.Set;

public record FilmEntryReplaceRequest(
        @NotBlank(message = "Title is required")
        @Size(max = 255, message = "Title must be at most 255 characters")
        String title,

        String synopsis,

        Set<@NotBlank(message = "Tag value must not be blank")
            @Size(max = 100, message = "Tag must be at most 100 characters") String> tag,

        /**
         * Optional on replace: when null/omitted, the existing owner relationship is preserved.
         * When supplied, the referenced filmmaker profile must exist.
         */
        Long ownerId,

        /**
         * Optional on replace: when null/omitted, the existing festival relationship is preserved.
         * When supplied, the referenced festival must exist.
         */
        Long festivalId,

        @Size(max = 1024, message = "screeningUrl must be at most 1024 characters")
        String screeningUrl,

        @Size(max = 1024, message = "posterUrl must be at most 1024 characters")
        String posterUrl
) {
    /** Convenience constructor preserving Phase 2 (Lab 02) signature. */
    public FilmEntryReplaceRequest(String title, String synopsis, Set<String> tag, Long ownerId) {
        this(title, synopsis, tag, ownerId, null, null, null);
    }
}
