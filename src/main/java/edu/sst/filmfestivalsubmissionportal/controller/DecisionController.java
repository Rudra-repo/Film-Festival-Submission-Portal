package edu.sst.filmfestivalsubmissionportal.controller;

import edu.sst.filmfestivalsubmissionportal.dto.request.DecisionCreateRequest;
import edu.sst.filmfestivalsubmissionportal.dto.request.DecisionUpdateRequest;
import edu.sst.filmfestivalsubmissionportal.dto.response.DecisionResponse;
import edu.sst.filmfestivalsubmissionportal.service.DecisionService;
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

@RestController
@RequestMapping("/api/decisions")
@RequiredArgsConstructor
@Tag(name = "Decisions", description = "Final SELECTED/DECLINED decisions and transactional publication")
public class DecisionController {

    private final DecisionService decisionService;

    @PostMapping
    @PreAuthorize("hasRole('ORGANIZER')")
    public ResponseEntity<DecisionResponse> create(@Valid @RequestBody DecisionCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(decisionService.create(request));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ORGANIZER', 'FILMMAKER')")
    public ResponseEntity<DecisionResponse> findById(@PathVariable Long id) {
        return ResponseEntity.ok(decisionService.findById(id));
    }

    @GetMapping("/entry/{entryId}")
    @PreAuthorize("hasAnyRole('ORGANIZER', 'FILMMAKER')")
    public ResponseEntity<DecisionResponse> findByEntryId(@PathVariable Long entryId) {
        return ResponseEntity.ok(decisionService.findByEntryId(entryId));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ORGANIZER')")
    public ResponseEntity<DecisionResponse> update(
            @PathVariable Long id,
            @Valid @RequestBody DecisionUpdateRequest request
    ) {
        return ResponseEntity.ok(decisionService.update(id, request));
    }

    @PostMapping("/{id}/publish")
    @PreAuthorize("hasRole('ORGANIZER')")
    @Operation(summary = "Atomically publish decision, lock jury reviews, and notify filmmaker (ORGANIZER)")
    public ResponseEntity<DecisionResponse> publish(@PathVariable Long id) {
        return ResponseEntity.ok(decisionService.publish(id));
    }
}
