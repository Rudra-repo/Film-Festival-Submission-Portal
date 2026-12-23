package edu.sst.filmfestivalsubmissionportal.controller;

import edu.sst.filmfestivalsubmissionportal.dto.request.FilmEntryCreateRequest;
import edu.sst.filmfestivalsubmissionportal.dto.request.FilmEntryPatchRequest;
import edu.sst.filmfestivalsubmissionportal.dto.request.FilmEntryReplaceRequest;
import edu.sst.filmfestivalsubmissionportal.dto.response.FilmEntryResponse;
import edu.sst.filmfestivalsubmissionportal.enums.EntryStatus;
import edu.sst.filmfestivalsubmissionportal.service.FilmEntryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/listings")
@RequiredArgsConstructor
@Tag(name = "Film Entries & Submissions", description = "Lab 02 film listings plus draft submission, poster upload, shortlisting, and organizer filtering")
public class FilmEntryController {

    private final FilmEntryService filmEntryService;

    @PostMapping
    @PreAuthorize("hasAnyRole('ORGANIZER', 'FILMMAKER')")
    @Operation(summary = "Create film entry / draft submission", description = "For FILMMAKER, ownership is always derived from the JWT.")
    public ResponseEntity<FilmEntryResponse> create(
            @Valid @RequestBody FilmEntryCreateRequest request
    ) {
        FilmEntryResponse response = filmEntryService.create(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ORGANIZER', 'FILMMAKER')")
    public ResponseEntity<List<FilmEntryResponse>> findAll() {
        return ResponseEntity.ok(filmEntryService.findAll());
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ORGANIZER', 'FILMMAKER')")
    public ResponseEntity<FilmEntryResponse> findById(@PathVariable Long id) {
        return ResponseEntity.ok(filmEntryService.findById(id));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ORGANIZER', 'FILMMAKER')")
    public ResponseEntity<FilmEntryResponse> replace(
            @PathVariable Long id,
            @Valid @RequestBody FilmEntryReplaceRequest request
    ) {
        return ResponseEntity.ok(filmEntryService.replace(id, request));
    }

    @PatchMapping("/{id}")
    @PreAuthorize("hasAnyRole('ORGANIZER', 'FILMMAKER')")
    public ResponseEntity<FilmEntryResponse> patch(
            @PathVariable Long id,
            @Valid @RequestBody FilmEntryPatchRequest request
    ) {
        return ResponseEntity.ok(filmEntryService.patch(id, request));
    }

    @GetMapping("/search")
    @PreAuthorize("hasAnyRole('ORGANIZER', 'FILMMAKER')")
    public ResponseEntity<List<FilmEntryResponse>> searchByTag(
            @RequestParam String tag
    ) {
        return ResponseEntity.ok(filmEntryService.searchByTag(tag));
    }

    @GetMapping("/by-owner/{ownerId}")
    @PreAuthorize("hasAnyRole('ORGANIZER', 'FILMMAKER')")
    public ResponseEntity<List<FilmEntryResponse>> findByOwnerId(@PathVariable Long ownerId) {
        return ResponseEntity.ok(filmEntryService.findByOwnerId(ownerId));
    }

    @PostMapping(value = "/{id}/poster", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('ORGANIZER', 'FILMMAKER')")
    @Operation(summary = "Upload poster image for a DRAFT entry (jpg/jpeg/png/webp, max 5 MB)")
    public ResponseEntity<FilmEntryResponse> uploadPoster(
            @PathVariable Long id,
            @RequestParam("file") MultipartFile file
    ) {
        return ResponseEntity.ok(filmEntryService.uploadPoster(id, file));
    }

    @PostMapping("/{id}/submit")
    @PreAuthorize("hasAnyRole('ORGANIZER', 'FILMMAKER')")
    @Operation(summary = "Submit a DRAFT entry before the festival deadline")
    public ResponseEntity<FilmEntryResponse> submit(@PathVariable Long id) {
        return ResponseEntity.ok(filmEntryService.submit(id));
    }

    @PostMapping("/{id}/shortlist")
    @PreAuthorize("hasRole('ORGANIZER')")
    @Operation(summary = "Shortlist a SUBMITTED entry (ORGANIZER)")
    public ResponseEntity<FilmEntryResponse> shortlist(@PathVariable Long id) {
        return ResponseEntity.ok(filmEntryService.shortlist(id));
    }

    @GetMapping("/submissions")
    @PreAuthorize("hasRole('ORGANIZER')")
    @Operation(summary = "Paginated organizer submission listing with festivalId, status, and tag filters (ORGANIZER)")
    public ResponseEntity<Page<FilmEntryResponse>> findSubmissions(
            @RequestParam(required = false) Long festivalId,
            @RequestParam(required = false) EntryStatus status,
            @RequestParam(required = false) String tag,
            @PageableDefault(size = 20) Pageable pageable
    ) {
        return ResponseEntity.ok(filmEntryService.findSubmissions(festivalId, status, tag, pageable));
    }
}
