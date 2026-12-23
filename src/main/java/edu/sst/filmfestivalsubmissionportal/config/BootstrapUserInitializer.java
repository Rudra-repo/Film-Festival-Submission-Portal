package edu.sst.filmfestivalsubmissionportal.config;

import edu.sst.filmfestivalsubmissionportal.entity.User;
import edu.sst.filmfestivalsubmissionportal.enums.UserRole;
import edu.sst.filmfestivalsubmissionportal.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Optionally provisions initial ORGANIZER and REVIEWER accounts strictly from
 * environment variables. No credentials are hardcoded and no public registration
 * endpoint exists for privileged roles.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class BootstrapUserInitializer implements ApplicationRunner {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.bootstrap.organizer-email:}")
    private String organizerEmail;

    @Value("${app.bootstrap.organizer-password:}")
    private String organizerPassword;

    @Value("${app.bootstrap.reviewer-email:}")
    private String reviewerEmail;

    @Value("${app.bootstrap.reviewer-password:}")
    private String reviewerPassword;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        provisionIfConfigured(organizerEmail, organizerPassword, UserRole.ORGANIZER);
        provisionIfConfigured(reviewerEmail, reviewerPassword, UserRole.REVIEWER);
    }

    private void provisionIfConfigured(String email, String rawPassword, UserRole role) {
        if (email == null || email.isBlank() || rawPassword == null || rawPassword.isBlank()) {
            return;
        }
        String normalizedEmail = email.trim();
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            return;
        }
        userRepository.save(User.builder()
                .email(normalizedEmail)
                .passwordHash(passwordEncoder.encode(rawPassword))
                .role(role)
                .enabled(true)
                .build());
        log.info("Provisioned bootstrap {} account for {}", role, normalizedEmail);
    }
}
