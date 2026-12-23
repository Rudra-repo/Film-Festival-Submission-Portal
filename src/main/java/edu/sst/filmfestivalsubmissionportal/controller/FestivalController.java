package edu.sst.filmfestivalsubmissionportal.controller;

import edu.sst.filmfestivalsubmissionportal.dto.request.FestivalCreateRequest;
import edu.sst.filmfestivalsubmissionportal.dto.request.FestivalUpdateRequest;
import edu.sst.filmfestivalsubmissionportal.dto.response.FestivalResponse;
import edu.sst.filmfestivalsubmissionportal.dto.response.FilmEntryResponse;
import edu.sst.filmfestivalsubmissionportal.enums.EntryStatus;
import edu.sst.filmfestivalsubmissionportal.service.FestivalService;
import edu.sst.filmfestivalsubmissionportal.service.FilmEntryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/festivals")
@RequiredArgsConstructor
@Tag(name = "Festivals", description = "Festival management and listing of festival submissions")
public class FestivalController {

    private final FestivalService festivalService;
    private final FilmEntryService filmEntryService;

    @PostMapping
    @PreAuthorize("hasRole('ORGANIZER')")
    @Operation(summary = "Create festival (ORGANIZER)")
    public ResponseEntity<FestivalResponse> create(@Valid @RequestBody FestivalCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(festivalService.create(request));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ORGANIZER', 'FILMMAKER')")
    @Operation(summary = "List all festivals (ORGANIZER, FILMMAKER)")
    public ResponseEntity<List<FestivalResponse>> findAll() {
        return ResponseEntity.ok(festivalService.findAll());
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ORGANIZER', 'FILMMAKER')")
    @Operation(summary = "Get festival by ID (ORGANIZER, FILMMAKER)")
    public ResponseEntity<FestivalResponse> findById(@PathVariable Long id) {
        return ResponseEntity.ok(festivalService.findById(id));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ORGANIZER')")
    @Operation(summary = "Update festival details and deadline (ORGANIZER)")
    public ResponseEntity<FestivalResponse> update(
            @PathVariable Long id,
            @Valid @RequestBody FestivalUpdateRequest request
    ) {
        return ResponseEntity.ok(festivalService.update(id, request));
    }

    @GetMapping("/{festivalId}/entries")
    @PreAuthorize("hasRole('ORGANIZER')")
    @Operation(summary = "List entries for a festival with optional status and tag filters (ORGANIZER)")
    public ResponseEntity<List<FilmEntryResponse>> findEntries(
            @PathVariable Long festivalId,
            @RequestParam(required = false) EntryStatus status,
            @RequestParam(required = false) String tag
    ) {
        return ResponseEntity.ok(filmEntryService.findByFestival(festivalId, status, tag));
    }
}
