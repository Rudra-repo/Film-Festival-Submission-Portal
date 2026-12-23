package edu.sst.filmfestivalsubmissionportal.service;

import edu.sst.filmfestivalsubmissionportal.dto.request.FilmmakerProfileCreateRequest;
import edu.sst.filmfestivalsubmissionportal.dto.request.FilmmakerProfilePatchRequest;
import edu.sst.filmfestivalsubmissionportal.dto.request.FilmmakerProfileReplaceRequest;
import edu.sst.filmfestivalsubmissionportal.dto.response.FilmmakerProfileResponse;
import edu.sst.filmfestivalsubmissionportal.entity.FilmmakerProfile;
import edu.sst.filmfestivalsubmissionportal.entity.User;
import edu.sst.filmfestivalsubmissionportal.exception.BadRequestException;
import edu.sst.filmfestivalsubmissionportal.exception.DuplicateResourceException;
import edu.sst.filmfestivalsubmissionportal.exception.ResourceNotFoundException;
import edu.sst.filmfestivalsubmissionportal.repository.FilmmakerProfileRepository;
import edu.sst.filmfestivalsubmissionportal.repository.UserRepository;
import edu.sst.filmfestivalsubmissionportal.security.CurrentUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashSet;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class FilmmakerProfileService {

    private final FilmmakerProfileRepository filmmakerProfileRepository;
    private final UserRepository userRepository;
    private final CurrentUserService currentUserService;

    @Transactional
    public FilmmakerProfileResponse create(FilmmakerProfileCreateRequest request) {
        String email = request.email().trim();
        ensureEmailAvailable(email, null);

        FilmmakerProfile profile = FilmmakerProfile.builder()
                .name(request.name().trim())
                .email(email)
                .bio(request.bio())
                .tag(TagUtils.sanitize(request.tag()))
                .build();

        FilmmakerProfile saved = filmmakerProfileRepository.save(profile);
        return toResponse(saved);
    }

    public List<FilmmakerProfileResponse> findAll() {
        return filmmakerProfileRepository.findAll()
                .stream()
                .map(this::toResponse)
                .toList();
    }

    public FilmmakerProfileResponse findById(Long id) {
        enforceProfileAccess(id);
        return toResponse(getProfileOrThrow(id));
    }

    @Transactional
    public FilmmakerProfileResponse replace(Long id, FilmmakerProfileReplaceRequest request) {
        enforceProfileAccess(id);
        FilmmakerProfile profile = getProfileOrThrow(id);
        String email = request.email().trim();
        ensureEmailAvailable(email, id);

        profile.setName(request.name().trim());
        profile.setEmail(email);
        profile.setBio(request.bio());
        profile.getTag().clear();
        profile.getTag().addAll(TagUtils.sanitize(request.tag()));

        FilmmakerProfile saved = filmmakerProfileRepository.save(profile);
        syncLinkedUserEmail(saved.getId(), email);
        return toResponse(saved);
    }

    @Transactional
    public FilmmakerProfileResponse patch(Long id, FilmmakerProfilePatchRequest request) {
        enforceProfileAccess(id);
        FilmmakerProfile profile = getProfileOrThrow(id);

        if (request.name() != null) {
            if (request.name().isBlank()) {
                throw new BadRequestException("Name cannot be blank");
            }
            profile.setName(request.name().trim());
        }

        if (request.email() != null) {
            if (request.email().isBlank()) {
                throw new BadRequestException("Email cannot be blank");
            }
            String email = request.email().trim();
            ensureEmailAvailable(email, id);
            profile.setEmail(email);
            syncLinkedUserEmail(profile.getId(), email);
        }

        if (request.bio() != null) {
            profile.setBio(request.bio());
        }

        if (request.tag() != null) {
            profile.getTag().clear();
            profile.getTag().addAll(TagUtils.sanitize(request.tag()));
        }

        FilmmakerProfile saved = filmmakerProfileRepository.save(profile);
        return toResponse(saved);
    }

    public List<FilmmakerProfileResponse> searchByTag(String tag) {
        if (tag == null || tag.isBlank()) {
            return List.of();
        }
        return filmmakerProfileRepository.findDistinctByTag(tag.trim())
                .stream()
                .map(this::toResponse)
                .toList();
    }

    private FilmmakerProfile getProfileOrThrow(Long id) {
        return filmmakerProfileRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Filmmaker profile not found with id: " + id));
    }

    private void enforceProfileAccess(Long profileId) {
        if (currentUserService.isOrganizer()) {
            return;
        }
        if (currentUserService.isFilmmaker()) {
            Long currentProfileId = currentUserService.requireCurrentProfileId();
            if (!currentProfileId.equals(profileId)) {
                throw new AccessDeniedException("You may only access your own filmmaker profile");
            }
            return;
        }
        throw new AccessDeniedException("You do not have permission to access filmmaker profiles");
    }

    private void ensureEmailAvailable(String email, Long currentProfileId) {
        filmmakerProfileRepository.findByEmailIgnoreCase(email)
                .filter(existing -> !existing.getId().equals(currentProfileId))
                .ifPresent(existing -> {
                    throw new DuplicateResourceException("Email already in use: " + email);
                });
        userRepository.findByEmailIgnoreCase(email)
                .filter(existingUser -> existingUser.getProfile() == null
                        || !existingUser.getProfile().getId().equals(currentProfileId))
                .ifPresent(existingUser -> {
                    throw new DuplicateResourceException("Email already in use: " + email);
                });
    }

    private void syncLinkedUserEmail(Long profileId, String newEmail) {
        userRepository.findByProfile_Id(profileId).ifPresent((User user) -> {
            user.setEmail(newEmail);
            userRepository.save(user);
        });
    }

    private FilmmakerProfileResponse toResponse(FilmmakerProfile profile) {
        return new FilmmakerProfileResponse(
                profile.getId(),
                profile.getName(),
                profile.getEmail(),
                profile.getBio(),
                new LinkedHashSet<>(profile.getTag())
        );
    }
}
