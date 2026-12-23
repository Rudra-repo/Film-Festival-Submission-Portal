package edu.sst.filmfestivalsubmissionportal.controller;

import edu.sst.filmfestivalsubmissionportal.dto.request.FilmmakerRegisterRequest;
import edu.sst.filmfestivalsubmissionportal.dto.request.LoginRequest;
import edu.sst.filmfestivalsubmissionportal.dto.response.AuthResponse;
import edu.sst.filmfestivalsubmissionportal.dto.response.UserResponse;
import edu.sst.filmfestivalsubmissionportal.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@Tag(name = "Authentication", description = "Filmmaker registration, JWT login, and current user identity")
public class AuthController {

    private final AuthService authService;

    @PostMapping("/register/filmmaker")
    @Operation(summary = "Register a new filmmaker account", description = "Public endpoint. Always assigns FILMMAKER role and creates a linked FilmmakerProfile.")
    @SecurityRequirements
    public ResponseEntity<AuthResponse> registerFilmmaker(
            @Valid @RequestBody FilmmakerRegisterRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.registerFilmmaker(request));
    }

    @PostMapping("/login")
    @Operation(summary = "Log in with email and password", description = "Public endpoint. Returns a signed HS256 JWT access token.")
    @SecurityRequirements
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(authService.login(request));
    }

    @GetMapping("/me")
    @Operation(summary = "Get current authenticated user info", description = "Requires valid Bearer JWT.")
    public ResponseEntity<UserResponse> me() {
        return ResponseEntity.ok(authService.me());
    }
}
