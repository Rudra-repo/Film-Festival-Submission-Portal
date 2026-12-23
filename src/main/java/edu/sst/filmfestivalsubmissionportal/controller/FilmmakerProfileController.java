package edu.sst.filmfestivalsubmissionportal.controller;

import edu.sst.filmfestivalsubmissionportal.dto.request.FilmmakerProfileCreateRequest;
import edu.sst.filmfestivalsubmissionportal.dto.request.FilmmakerProfilePatchRequest;
import edu.sst.filmfestivalsubmissionportal.dto.request.FilmmakerProfileReplaceRequest;
import edu.sst.filmfestivalsubmissionportal.dto.response.FilmmakerProfileResponse;
import edu.sst.filmfestivalsubmissionportal.service.FilmmakerProfileService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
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

import java.util.List;

@RestController
@RequestMapping("/api/profiles")
@RequiredArgsConstructor
@Tag(name = "Filmmaker Profiles", description = "Lab 02 filmmaker profile CRUD and exact case-insensitive tag search")
public class FilmmakerProfileController {

    private final FilmmakerProfileService filmmakerProfileService;

    @PostMapping
    @PreAuthorize("hasRole('ORGANIZER')")
    @Operation(summary = "Create filmmaker profile (ORGANIZER)")
    public ResponseEntity<FilmmakerProfileResponse> create(
            @Valid @RequestBody FilmmakerProfileCreateRequest request
    ) {
        FilmmakerProfileResponse response = filmmakerProfileService.create(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping
    @PreAuthorize("hasRole('ORGANIZER')")
    @Operation(summary = "List all filmmaker profiles (ORGANIZER)")
    public ResponseEntity<List<FilmmakerProfileResponse>> findAll() {
        return ResponseEntity.ok(filmmakerProfileService.findAll());
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ORGANIZER', 'FILMMAKER')")
    @Operation(summary = "Get filmmaker profile by ID (ORGANIZER or owning FILMMAKER)")
    public ResponseEntity<FilmmakerProfileResponse> findById(@PathVariable Long id) {
        return ResponseEntity.ok(filmmakerProfileService.findById(id));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ORGANIZER', 'FILMMAKER')")
    @Operation(summary = "Replace filmmaker profile (ORGANIZER or owning FILMMAKER)")
    public ResponseEntity<FilmmakerProfileResponse> replace(
            @PathVariable Long id,
            @Valid @RequestBody FilmmakerProfileReplaceRequest request
    ) {
        return ResponseEntity.ok(filmmakerProfileService.replace(id, request));
    }

    @PatchMapping("/{id}")
    @PreAuthorize("hasAnyRole('ORGANIZER', 'FILMMAKER')")
    @Operation(summary = "Partially update filmmaker profile (ORGANIZER or owning FILMMAKER)")
    public ResponseEntity<FilmmakerProfileResponse> patch(
            @PathVariable Long id,
            @Valid @RequestBody FilmmakerProfilePatchRequest request
    ) {
        return ResponseEntity.ok(filmmakerProfileService.patch(id, request));
    }

    @GetMapping("/search")
    @PreAuthorize("hasRole('ORGANIZER')")
    @Operation(summary = "Search filmmaker profiles by exact case-insensitive tag (ORGANIZER)")
    public ResponseEntity<List<FilmmakerProfileResponse>> searchByTag(
            @RequestParam String tag
    ) {
        return ResponseEntity.ok(filmmakerProfileService.searchByTag(tag));
    }
}
