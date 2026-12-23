package edu.sst.filmfestivalsubmissionportal.controller;

import edu.sst.filmfestivalsubmissionportal.dto.request.JuryReviewCreateRequest;
import edu.sst.filmfestivalsubmissionportal.dto.request.JuryReviewUpdateRequest;
import edu.sst.filmfestivalsubmissionportal.dto.response.JuryReviewResponse;
import edu.sst.filmfestivalsubmissionportal.service.JuryReviewService;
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
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/reviews")
@RequiredArgsConstructor
@Tag(name = "Jury Reviews", description = "Internal jury scoring (1–10) and notes; locked once decision is published")
public class JuryReviewController {

    private final JuryReviewService juryReviewService;

    @PostMapping
    @PreAuthorize("hasRole('REVIEWER')")
    @Operation(summary = "Submit a jury review for an assigned entry (REVIEWER)")
    public ResponseEntity<JuryReviewResponse> create(@Valid @RequestBody JuryReviewCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(juryReviewService.create(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('REVIEWER')")
    @Operation(summary = "Update own unlocked jury review (REVIEWER)")
    public ResponseEntity<JuryReviewResponse> update(
            @PathVariable Long id,
            @Valid @RequestBody JuryReviewUpdateRequest request
    ) {
        return ResponseEntity.ok(juryReviewService.update(id, request));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ORGANIZER', 'REVIEWER')")
    public ResponseEntity<JuryReviewResponse> findById(@PathVariable Long id) {
        return ResponseEntity.ok(juryReviewService.findById(id));
    }

    @GetMapping("/assignment/{assignmentId}")
    @PreAuthorize("hasAnyRole('ORGANIZER', 'REVIEWER')")
    public ResponseEntity<JuryReviewResponse> findByAssignmentId(@PathVariable Long assignmentId) {
        return ResponseEntity.ok(juryReviewService.findByAssignmentId(assignmentId));
    }

    @GetMapping("/entry/{entryId}")
    @PreAuthorize("hasAnyRole('ORGANIZER', 'REVIEWER')")
    public ResponseEntity<List<JuryReviewResponse>> findByEntryId(@PathVariable Long entryId) {
        return ResponseEntity.ok(juryReviewService.findByEntryId(entryId));
    }
}
