package edu.sst.filmfestivalsubmissionportal.controller;

import edu.sst.filmfestivalsubmissionportal.dto.request.ReviewAssignmentCreateRequest;
import edu.sst.filmfestivalsubmissionportal.dto.response.ReviewAssignmentResponse;
import edu.sst.filmfestivalsubmissionportal.service.ReviewAssignmentService;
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
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/assignments")
@RequiredArgsConstructor
@Tag(name = "Review Assignments", description = "Assign submitted/shortlisted films to reviewers")
public class ReviewAssignmentController {

    private final ReviewAssignmentService reviewAssignmentService;

    @PostMapping
    @PreAuthorize("hasRole('ORGANIZER')")
    @Operation(summary = "Assign a reviewer to a SUBMITTED or SHORTLISTED film entry (ORGANIZER)")
    public ResponseEntity<ReviewAssignmentResponse> create(
            @Valid @RequestBody ReviewAssignmentCreateRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(reviewAssignmentService.create(request));
    }

    @GetMapping
    @PreAuthorize("hasRole('ORGANIZER')")
    public ResponseEntity<List<ReviewAssignmentResponse>> findAll() {
        return ResponseEntity.ok(reviewAssignmentService.findAll());
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ORGANIZER', 'REVIEWER')")
    public ResponseEntity<ReviewAssignmentResponse> findById(@PathVariable Long id) {
        return ResponseEntity.ok(reviewAssignmentService.findById(id));
    }

    @GetMapping("/reviewer/me")
    @PreAuthorize("hasRole('REVIEWER')")
    @Operation(summary = "List assignments belonging to the authenticated reviewer (REVIEWER)")
    public ResponseEntity<List<ReviewAssignmentResponse>> findMine() {
        return ResponseEntity.ok(reviewAssignmentService.findMine());
    }

    @GetMapping("/entry/{entryId}")
    @PreAuthorize("hasRole('ORGANIZER')")
    public ResponseEntity<List<ReviewAssignmentResponse>> findByEntryId(@PathVariable Long entryId) {
        return ResponseEntity.ok(reviewAssignmentService.findByEntryId(entryId));
    }
}
