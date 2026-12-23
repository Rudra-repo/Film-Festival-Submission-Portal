package edu.sst.filmfestivalsubmissionportal.service;

import edu.sst.filmfestivalsubmissionportal.dto.request.FilmEntryCreateRequest;
import edu.sst.filmfestivalsubmissionportal.dto.request.FilmEntryPatchRequest;
import edu.sst.filmfestivalsubmissionportal.dto.request.FilmEntryReplaceRequest;
import edu.sst.filmfestivalsubmissionportal.dto.response.FilmEntryResponse;
import edu.sst.filmfestivalsubmissionportal.entity.Festival;
import edu.sst.filmfestivalsubmissionportal.entity.FilmEntry;
import edu.sst.filmfestivalsubmissionportal.entity.FilmmakerProfile;
import edu.sst.filmfestivalsubmissionportal.enums.EntryStatus;
import edu.sst.filmfestivalsubmissionportal.enums.FestivalStatus;
import edu.sst.filmfestivalsubmissionportal.exception.BadRequestException;
import edu.sst.filmfestivalsubmissionportal.exception.InvalidStateTransitionException;
import edu.sst.filmfestivalsubmissionportal.exception.ResourceNotFoundException;
import edu.sst.filmfestivalsubmissionportal.repository.FestivalRepository;
import edu.sst.filmfestivalsubmissionportal.repository.FilmEntryRepository;
import edu.sst.filmfestivalsubmissionportal.repository.FilmmakerProfileRepository;
import edu.sst.filmfestivalsubmissionportal.security.CurrentUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.net.URI;
import java.time.Instant;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class FilmEntryService {

    private static final Set<EntryStatus> NON_DRAFT_STATUSES = Set.of(
            EntryStatus.SUBMITTED,
            EntryStatus.SHORTLISTED
    );

    private final FilmEntryRepository filmEntryRepository;
    private final FilmmakerProfileRepository filmmakerProfileRepository;
    private final FestivalRepository festivalRepository;
    private final FileStorageService fileStorageService;
    private final CurrentUserService currentUserService;

    @Transactional
    public FilmEntryResponse create(FilmEntryCreateRequest request) {
        Long resolvedOwnerId;
        if (currentUserService.isFilmmaker()) {
            // Never trust ownerId supplied by a filmmaker request.
            resolvedOwnerId = currentUserService.requireCurrentProfileId();
        } else if (currentUserService.isOrganizer()) {
            if (request.ownerId() == null) {
                throw new BadRequestException("ownerId is required");
            }
            resolvedOwnerId = request.ownerId();
        } else {
            throw new AccessDeniedException("You do not have permission to create film entries");
        }

        FilmmakerProfile owner = getOwnerOrThrow(resolvedOwnerId);
        Festival festival = request.festivalId() != null ? getFestivalOrThrow(request.festivalId()) : null;
        String screeningUrl = validateAndNormalizeUrl(request.screeningUrl(), "screeningUrl");
        String posterUrl = validateAndNormalizePosterUrl(request.posterUrl());

        FilmEntry entry = FilmEntry.builder()
                .title(request.title().trim())
                .synopsis(request.synopsis())
                .tag(TagUtils.sanitize(request.tag()))
                .owner(owner)
                .festival(festival)
                .screeningUrl(screeningUrl)
                .posterUrl(posterUrl)
                .status(EntryStatus.DRAFT)
                .build();

        FilmEntry saved = filmEntryRepository.save(entry);
        return toResponse(saved);
    }

    public List<FilmEntryResponse> findAll() {
        List<FilmEntry> entries;
        if (currentUserService.isOrganizer()) {
            entries = filmEntryRepository.findAll();
        } else if (currentUserService.isFilmmaker()) {
            entries = filmEntryRepository.findByOwner_Id(currentUserService.requireCurrentProfileId());
        } else {
            throw new AccessDeniedException("You do not have permission to view film entries");
        }
        return entries.stream()
                .map(this::toResponse)
                .toList();
    }

    public FilmEntryResponse findById(Long id) {
        FilmEntry entry = getEntryOrThrow(id);
        enforceEntryAccess(entry);
        return toResponse(entry);
    }

    @Transactional
    public FilmEntryResponse replace(Long id, FilmEntryReplaceRequest request) {
        FilmEntry entry = getEntryForUpdateOrThrow(id);
        enforceEntryAccess(entry);
        ensureDraft(entry, "edit");

        String screeningUrl = validateAndNormalizeUrl(request.screeningUrl(), "screeningUrl");
        String posterUrl = validateAndNormalizePosterUrl(request.posterUrl());

        entry.setTitle(request.title().trim());
        entry.setSynopsis(request.synopsis());
        entry.getTag().clear();
        entry.getTag().addAll(TagUtils.sanitize(request.tag()));
        entry.setScreeningUrl(screeningUrl);
        entry.setPosterUrl(posterUrl);

        if (currentUserService.isOrganizer() && request.ownerId() != null) {
            entry.setOwner(getOwnerOrThrow(request.ownerId()));
        }
        if (request.festivalId() != null) {
            entry.setFestival(getFestivalOrThrow(request.festivalId()));
        }

        FilmEntry saved = filmEntryRepository.save(entry);
        return toResponse(saved);
    }

    @Transactional
    public FilmEntryResponse patch(Long id, FilmEntryPatchRequest request) {
        FilmEntry entry = getEntryForUpdateOrThrow(id);
        enforceEntryAccess(entry);
        ensureDraft(entry, "edit");

        if (request.title() != null) {
            if (request.title().isBlank()) {
                throw new BadRequestException("Title cannot be blank");
            }
            entry.setTitle(request.title().trim());
        }

        if (request.synopsis() != null) {
            entry.setSynopsis(request.synopsis());
        }

        if (request.tag() != null) {
            entry.getTag().clear();
            entry.getTag().addAll(TagUtils.sanitize(request.tag()));
        }

        if (currentUserService.isOrganizer() && request.ownerId() != null) {
            entry.setOwner(getOwnerOrThrow(request.ownerId()));
        }

        if (request.festivalId() != null) {
            entry.setFestival(getFestivalOrThrow(request.festivalId()));
        }

        if (request.screeningUrl() != null) {
            entry.setScreeningUrl(request.screeningUrl().isBlank()
                    ? ""
                    : validateAndNormalizeUrl(request.screeningUrl(), "screeningUrl"));
        }

        if (request.posterUrl() != null) {
            entry.setPosterUrl(request.posterUrl().isBlank()
                    ? ""
                    : validateAndNormalizePosterUrl(request.posterUrl()));
        }

        FilmEntry saved = filmEntryRepository.save(entry);
        return toResponse(saved);
    }

    @Transactional
    public FilmEntryResponse uploadPoster(Long id, MultipartFile file) {
        FilmEntry entry = getEntryForUpdateOrThrow(id);
        enforceEntryAccess(entry);
        ensureDraft(entry, "upload a poster for");

        String storedPath = fileStorageService.storePoster(id, file);
        entry.setPosterUrl(storedPath);
        return toResponse(filmEntryRepository.save(entry));
    }

    @Transactional
    public FilmEntryResponse submit(Long id) {
        FilmEntry entry = getEntryForUpdateOrThrow(id);
        enforceEntryAccess(entry);
        if (entry.getStatus() != EntryStatus.DRAFT) {
            throw new InvalidStateTransitionException(
                    "Only DRAFT entries can be submitted; current status: " + entry.getStatus()
            );
        }

        Festival festival = entry.getFestival();
        if (festival == null) {
            throw new BadRequestException("A festival must be assigned before submitting");
        }
        if (entry.getScreeningUrl() == null || entry.getScreeningUrl().isBlank()) {
            throw new BadRequestException("A screening URL is required before submitting");
        }
        if (festival.getStatus() == FestivalStatus.CLOSED) {
            throw new InvalidStateTransitionException("Festival is closed for submissions: " + festival.getName());
        }
        if (Instant.now().isAfter(festival.getSubmissionDeadline())) {
            throw new InvalidStateTransitionException(
                    "Submission deadline has passed for festival: " + festival.getName()
            );
        }

        entry.setStatus(EntryStatus.SUBMITTED);
        entry.setSubmittedAt(Instant.now());
        return toResponse(filmEntryRepository.save(entry));
    }

    @Transactional
    public FilmEntryResponse shortlist(Long id) {
        FilmEntry entry = getEntryForUpdateOrThrow(id);
        if (entry.getStatus() != EntryStatus.SUBMITTED) {
            throw new InvalidStateTransitionException(
                    "Only SUBMITTED entries can be shortlisted; current status: " + entry.getStatus()
            );
        }

        entry.setStatus(EntryStatus.SHORTLISTED);
        return toResponse(filmEntryRepository.save(entry));
    }

    public List<FilmEntryResponse> searchByTag(String tag) {
        if (tag == null || tag.isBlank()) {
            return List.of();
        }
        String trimmedTag = tag.trim();
        List<FilmEntry> matches;
        if (currentUserService.isOrganizer()) {
            matches = filmEntryRepository.findDistinctByTag(trimmedTag);
        } else if (currentUserService.isFilmmaker()) {
            matches = filmEntryRepository.findDistinctByOwner_IdAndTag(
                    currentUserService.requireCurrentProfileId(),
                    trimmedTag
            );
        } else {
            throw new AccessDeniedException("You do not have permission to search film entries");
        }
        return matches.stream()
                .map(this::toResponse)
                .toList();
    }

    public List<FilmEntryResponse> findByOwnerId(Long ownerId) {
        if (currentUserService.isFilmmaker()) {
            Long currentProfileId = currentUserService.requireCurrentProfileId();
            if (!currentProfileId.equals(ownerId)) {
                throw new AccessDeniedException("You may only view your own film entries");
            }
        } else if (!currentUserService.isOrganizer()) {
            throw new AccessDeniedException("You do not have permission to view filmmaker entries");
        }
        if (!filmmakerProfileRepository.existsById(ownerId)) {
            throw new ResourceNotFoundException("Filmmaker profile not found with id: " + ownerId);
        }
        return filmEntryRepository.findByOwner_Id(ownerId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    public List<FilmEntryResponse> findByFestival(Long festivalId, EntryStatus status, String tag) {
        ensureFestivalExists(festivalId);
        String normalizedTag = normalizeTag(tag);
        Collection<EntryStatus> statuses = status != null
                ? Set.of(status)
                : Set.of(EntryStatus.DRAFT, EntryStatus.SUBMITTED, EntryStatus.SHORTLISTED);
        return filmEntryRepository.findFiltered(festivalId, statuses, normalizedTag, Pageable.unpaged())
                .getContent()
                .stream()
                .map(this::toResponse)
                .toList();
    }

    public Page<FilmEntryResponse> findSubmissions(
            Long festivalId,
            EntryStatus status,
            String tag,
            Pageable pageable
    ) {
        if (festivalId != null) {
            ensureFestivalExists(festivalId);
        }
        Collection<EntryStatus> statuses = status != null ? Set.of(status) : NON_DRAFT_STATUSES;
        return filmEntryRepository.findFiltered(festivalId, statuses, normalizeTag(tag), pageable)
                .map(this::toResponse);
    }

    private void enforceEntryAccess(FilmEntry entry) {
        if (currentUserService.isOrganizer()) {
            return;
        }
        if (currentUserService.isFilmmaker()) {
            Long currentProfileId = currentUserService.requireCurrentProfileId();
            if (!entry.getOwner().getId().equals(currentProfileId)) {
                throw new AccessDeniedException("You may only access your own film entries");
            }
            return;
        }
        throw new AccessDeniedException("You do not have permission to access film entries");
    }

    private void ensureDraft(FilmEntry entry, String action) {
        if (entry.getStatus() != EntryStatus.DRAFT) {
            throw new InvalidStateTransitionException(
                    "Cannot " + action + " a film entry with status " + entry.getStatus()
                            + "; only DRAFT entries may be modified"
            );
        }
    }

    private FilmEntry getEntryOrThrow(Long id) {
        return filmEntryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Film entry not found with id: " + id));
    }

    private FilmEntry getEntryForUpdateOrThrow(Long id) {
        return filmEntryRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Film entry not found with id: " + id));
    }

    private FilmmakerProfile getOwnerOrThrow(Long ownerId) {
        return filmmakerProfileRepository.findById(ownerId)
                .orElseThrow(() -> new ResourceNotFoundException("Filmmaker profile not found with id: " + ownerId));
    }

    private Festival getFestivalOrThrow(Long festivalId) {
        return festivalRepository.findById(festivalId)
                .orElseThrow(() -> new ResourceNotFoundException("Festival not found with id: " + festivalId));
    }

    private void ensureFestivalExists(Long festivalId) {
        if (!festivalRepository.existsById(festivalId)) {
            throw new ResourceNotFoundException("Festival not found with id: " + festivalId);
        }
    }

    private String normalizeTag(String tag) {
        if (tag == null || tag.isBlank()) {
            return null;
        }
        return tag.trim();
    }

    private String validateAndNormalizePosterUrl(String rawUrl) {
        if (rawUrl == null) {
            return null;
        }
        String trimmed = rawUrl.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        if (trimmed.startsWith("/uploads/posters/")) {
            String remainder = trimmed.substring("/uploads/posters/".length());
            if (remainder.isEmpty() || remainder.contains("..") || remainder.contains("/") || remainder.contains("\\")) {
                throw new BadRequestException("posterUrl must be a valid http/https URL or safe poster path");
            }
            return trimmed;
        }
        return validateAndNormalizeUrl(trimmed, "posterUrl");
    }

    private String validateAndNormalizeUrl(String rawUrl, String fieldName) {
        if (rawUrl == null) {
            return null;
        }
        String trimmed = rawUrl.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        try {
            URI uri = URI.create(trimmed);
            String scheme = uri.getScheme();
            if (scheme == null || (!scheme.equalsIgnoreCase("http") && !scheme.equalsIgnoreCase("https"))
                    || uri.getHost() == null || uri.getHost().isBlank()) {
                throw new BadRequestException(fieldName + " must be a valid http or https URL");
            }
            return trimmed;
        } catch (IllegalArgumentException ex) {
            throw new BadRequestException(fieldName + " must be a valid http or https URL");
        }
    }

    private FilmEntryResponse toResponse(FilmEntry entry) {
        FilmmakerProfile owner = entry.getOwner();
        Festival festival = entry.getFestival();
        return new FilmEntryResponse(
                entry.getId(),
                entry.getTitle(),
                entry.getSynopsis(),
                new LinkedHashSet<>(entry.getTag()),
                owner.getId(),
                owner.getName(),
                entry.getCreatedAt(),
                festival != null ? festival.getId() : null,
                festival != null ? festival.getName() : null,
                entry.getScreeningUrl(),
                entry.getPosterUrl(),
                entry.getStatus(),
                entry.getSubmittedAt()
        );
    }
}
