package edu.sst.filmfestivalsubmissionportal.controller;

import edu.sst.filmfestivalsubmissionportal.dto.response.MarkAllReadResponse;
import edu.sst.filmfestivalsubmissionportal.dto.response.NotificationResponse;
import edu.sst.filmfestivalsubmissionportal.service.NotificationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
@Tag(name = "Notifications", description = "In-app filmmaker notifications for published decisions")
public class NotificationController {

    private final NotificationService notificationService;

    @GetMapping("/me")
    @PreAuthorize("hasRole('FILMMAKER')")
    @Operation(summary = "List all notifications for the authenticated filmmaker")
    public ResponseEntity<List<NotificationResponse>> findMyNotifications() {
        return ResponseEntity.ok(notificationService.findMyNotifications());
    }

    @GetMapping("/me/unread")
    @PreAuthorize("hasRole('FILMMAKER')")
    public ResponseEntity<List<NotificationResponse>> findMyUnreadNotifications() {
        return ResponseEntity.ok(notificationService.findMyUnreadNotifications());
    }

    @PatchMapping("/{id}/read")
    @PreAuthorize("hasRole('FILMMAKER')")
    public ResponseEntity<NotificationResponse> markAsRead(@PathVariable Long id) {
        return ResponseEntity.ok(notificationService.markAsRead(id));
    }

    @PatchMapping("/me/read-all")
    @PreAuthorize("hasRole('FILMMAKER')")
    @Operation(summary = "Mark all unread notifications as read for the authenticated filmmaker")
    public ResponseEntity<MarkAllReadResponse> markAllAsRead() {
        return ResponseEntity.ok(notificationService.markAllAsRead());
    }
}
