package edu.sst.filmfestivalsubmissionportal.security;

import edu.sst.filmfestivalsubmissionportal.enums.UserRole;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class CurrentUserService {

    public Optional<UserPrincipal> getCurrentPrincipal() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()) {
            return Optional.empty();
        }
        if (auth.getPrincipal() instanceof UserPrincipal principal) {
            return Optional.of(principal);
        }
        return Optional.empty();
    }

    public boolean hasRole(UserRole role) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()) {
            return false;
        }
        String expected = "ROLE_" + role.name();
        for (GrantedAuthority authority : auth.getAuthorities()) {
            if (expected.equals(authority.getAuthority())) {
                return true;
            }
        }
        return false;
    }

    public boolean isOrganizer() {
        return hasRole(UserRole.ORGANIZER);
    }

    public boolean isFilmmaker() {
        return hasRole(UserRole.FILMMAKER);
    }

    public boolean isReviewer() {
        return hasRole(UserRole.REVIEWER);
    }

    public Long requireCurrentUserId() {
        return getCurrentPrincipal()
                .map(UserPrincipal::getId)
                .orElseThrow(() -> new AccessDeniedException("Authenticated user account is required"));
    }

    public Long requireCurrentProfileId() {
        UserPrincipal principal = getCurrentPrincipal()
                .orElseThrow(() -> new AccessDeniedException("Authenticated filmmaker account is required"));
        if (principal.getProfileId() == null) {
            throw new AccessDeniedException("No filmmaker profile is linked to this account");
        }
        return principal.getProfileId();
    }
}
