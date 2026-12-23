package edu.sst.filmfestivalsubmissionportal.service;

import edu.sst.filmfestivalsubmissionportal.dto.request.FilmmakerRegisterRequest;
import edu.sst.filmfestivalsubmissionportal.dto.request.LoginRequest;
import edu.sst.filmfestivalsubmissionportal.dto.response.AuthResponse;
import edu.sst.filmfestivalsubmissionportal.dto.response.UserResponse;
import edu.sst.filmfestivalsubmissionportal.entity.FilmmakerProfile;
import edu.sst.filmfestivalsubmissionportal.entity.User;
import edu.sst.filmfestivalsubmissionportal.enums.UserRole;
import edu.sst.filmfestivalsubmissionportal.exception.DuplicateResourceException;
import edu.sst.filmfestivalsubmissionportal.repository.FilmmakerProfileRepository;
import edu.sst.filmfestivalsubmissionportal.repository.UserRepository;
import edu.sst.filmfestivalsubmissionportal.security.CurrentUserService;
import edu.sst.filmfestivalsubmissionportal.security.JwtService;
import edu.sst.filmfestivalsubmissionportal.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final FilmmakerProfileRepository filmmakerProfileRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final CurrentUserService currentUserService;

    @Transactional
    public AuthResponse registerFilmmaker(FilmmakerRegisterRequest request) {
        String email = request.email().trim();
        if (userRepository.existsByEmailIgnoreCase(email)
                || filmmakerProfileRepository.findByEmailIgnoreCase(email).isPresent()) {
            throw new DuplicateResourceException("Email already registered: " + email);
        }

        FilmmakerProfile profile = filmmakerProfileRepository.save(
                FilmmakerProfile.builder()
                        .name(request.name().trim())
                        .email(email)
                        .bio(request.bio())
                        .tag(TagUtils.sanitize(request.tags()))
                        .build()
        );

        User user = userRepository.save(
                User.builder()
                        .email(email)
                        .passwordHash(passwordEncoder.encode(request.password()))
                        .role(UserRole.FILMMAKER)
                        .enabled(true)
                        .profile(profile)
                        .build()
        );

        UserPrincipal principal = UserPrincipal.fromUser(user);
        return buildAuthResponse(principal);
    }

    public AuthResponse login(LoginRequest request) {
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.email().trim(), request.password())
        );
        UserPrincipal principal = (UserPrincipal) authentication.getPrincipal();
        return buildAuthResponse(principal);
    }

    public UserResponse me() {
        UserPrincipal principal = currentUserService.getCurrentPrincipal()
                .orElseThrow(() -> new AccessDeniedException("Authentication required"));
        return toUserResponse(principal);
    }

    private AuthResponse buildAuthResponse(UserPrincipal principal) {
        String token = jwtService.generateToken(principal);
        return new AuthResponse(token, "Bearer", jwtService.getExpirationMs(), toUserResponse(principal));
    }

    private UserResponse toUserResponse(UserPrincipal principal) {
        return new UserResponse(
                principal.getId(),
                principal.getUsername(),
                principal.getRole(),
                principal.getProfileId(),
                principal.isEnabled()
        );
    }
}
