package edu.sst.filmfestivalsubmissionportal;

import com.fasterxml.jackson.databind.ObjectMapper;
import edu.sst.filmfestivalsubmissionportal.dto.request.FestivalCreateRequest;
import edu.sst.filmfestivalsubmissionportal.dto.request.FestivalUpdateRequest;
import edu.sst.filmfestivalsubmissionportal.dto.request.FilmEntryCreateRequest;
import edu.sst.filmfestivalsubmissionportal.dto.request.FilmEntryPatchRequest;
import edu.sst.filmfestivalsubmissionportal.dto.request.FilmEntryReplaceRequest;
import edu.sst.filmfestivalsubmissionportal.entity.Festival;
import edu.sst.filmfestivalsubmissionportal.entity.FilmEntry;
import edu.sst.filmfestivalsubmissionportal.entity.FilmmakerProfile;
import edu.sst.filmfestivalsubmissionportal.enums.EntryStatus;
import edu.sst.filmfestivalsubmissionportal.enums.FestivalStatus;
import edu.sst.filmfestivalsubmissionportal.repository.DecisionRepository;
import edu.sst.filmfestivalsubmissionportal.repository.FestivalRepository;
import edu.sst.filmfestivalsubmissionportal.repository.FilmEntryRepository;
import edu.sst.filmfestivalsubmissionportal.repository.FilmmakerProfileRepository;
import edu.sst.filmfestivalsubmissionportal.repository.JuryReviewRepository;
import edu.sst.filmfestivalsubmissionportal.repository.NotificationRepository;
import edu.sst.filmfestivalsubmissionportal.repository.ReviewAssignmentRepository;
import edu.sst.filmfestivalsubmissionportal.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Set;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@WithMockUser(roles = "ORGANIZER")
class FestivalAndSubmissionIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private FilmmakerProfileRepository filmmakerProfileRepository;

    @Autowired
    private FestivalRepository festivalRepository;

    @Autowired
    private FilmEntryRepository filmEntryRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ReviewAssignmentRepository reviewAssignmentRepository;

    @Autowired
    private JuryReviewRepository juryReviewRepository;

    @Autowired
    private DecisionRepository decisionRepository;

    @Autowired
    private NotificationRepository notificationRepository;

    private FilmmakerProfile filmmaker;
    private Festival openFestival;
    private Festival expiredFestival;

    @BeforeEach
    void setUp() {
        notificationRepository.deleteAll();
        decisionRepository.deleteAll();
        juryReviewRepository.deleteAll();
        reviewAssignmentRepository.deleteAll();
        userRepository.deleteAll();
        filmEntryRepository.deleteAll();
        festivalRepository.deleteAll();
        filmmakerProfileRepository.deleteAll();
        notificationRepository.flush();
        decisionRepository.flush();
        juryReviewRepository.flush();
        reviewAssignmentRepository.flush();
        userRepository.flush();
        filmEntryRepository.flush();
        festivalRepository.flush();
        filmmakerProfileRepository.flush();

        filmmaker = filmmakerProfileRepository.save(FilmmakerProfile.builder()
                .name("Riya Sen")
                .email("riya@example.com")
                .bio("Documentary director")
                .tag(Set.of("documentary"))
                .build());

        openFestival = festivalRepository.save(Festival.builder()
                .name("Monsoon Indie Fest")
                .description("Annual independent cinema showcase")
                .submissionDeadline(Instant.now().plus(7, ChronoUnit.DAYS))
                .startDate(LocalDate.now().plusDays(14))
                .endDate(LocalDate.now().plusDays(20))
                .status(FestivalStatus.OPEN)
                .build());

        expiredFestival = festivalRepository.save(Festival.builder()
                .name("Past Fest")
                .description("Closed deadline festival")
                .submissionDeadline(Instant.now().minus(2, ChronoUnit.DAYS))
                .startDate(LocalDate.now().plusDays(5))
                .endDate(LocalDate.now().plusDays(10))
                .status(FestivalStatus.OPEN)
                .build());
    }

    @Test
    void createRetrieveListAndUpdateFestival() throws Exception {
        FestivalCreateRequest createReq = new FestivalCreateRequest(
                "Winter Doc Fest",
                "Focus on global documentaries",
                Instant.now().plus(10, ChronoUnit.DAYS),
                LocalDate.now().plusDays(20),
                LocalDate.now().plusDays(25),
                FestivalStatus.UPCOMING
        );

        String body = mockMvc.perform(post("/api/festivals")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.name").value("Winter Doc Fest"))
                .andExpect(jsonPath("$.status").value("UPCOMING"))
                .andExpect(jsonPath("$.createdAt").exists())
                .andReturn()
                .getResponse()
                .getContentAsString();

        Long id = objectMapper.readTree(body).get("id").asLong();

        mockMvc.perform(get("/api/festivals/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Winter Doc Fest"));

        mockMvc.perform(get("/api/festivals"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)));

        FestivalUpdateRequest updateReq = new FestivalUpdateRequest(
                "Winter Doc Fest 2026",
                "Updated description",
                Instant.now().plus(12, ChronoUnit.DAYS),
                LocalDate.now().plusDays(20),
                LocalDate.now().plusDays(26),
                FestivalStatus.OPEN
        );

        mockMvc.perform(put("/api/festivals/{id}", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Winter Doc Fest 2026"))
                .andExpect(jsonPath("$.status").value("OPEN"));

        // Invalid schedule: endDate before startDate
        FestivalCreateRequest invalidDates = new FestivalCreateRequest(
                "Bad Fest",
                "Invalid",
                Instant.now().plus(5, ChronoUnit.DAYS),
                LocalDate.now().plusDays(15),
                LocalDate.now().plusDays(10),
                FestivalStatus.OPEN
        );

        mockMvc.perform(post("/api/festivals")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidDates)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void createAndUpdateDraftSubmissionWithValidation() throws Exception {
        FilmEntryCreateRequest draftReq = new FilmEntryCreateRequest(
                "Salt & Tide",
                "Draft synopsis",
                Set.of("Documentary", "short-film"),
                filmmaker.getId(),
                openFestival.getId(),
                "https://vimeo.com/123456789",
                null
        );

        String body = mockMvc.perform(post("/api/listings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(draftReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.festivalId").value(openFestival.getId()))
                .andExpect(jsonPath("$.festivalName").value("Monsoon Indie Fest"))
                .andExpect(jsonPath("$.screeningUrl").value("https://vimeo.com/123456789"))
                .andExpect(jsonPath("$.submittedAt").value(nullValue()))
                .andReturn()
                .getResponse()
                .getContentAsString();

        Long entryId = objectMapper.readTree(body).get("id").asLong();

        FilmEntryPatchRequest patchReq = new FilmEntryPatchRequest(
                "Salt & Tide (Final Cut)",
                null,
                null,
                null,
                null,
                "https://vimeo.com/987654321",
                null
        );

        mockMvc.perform(patch("/api/listings/{id}", entryId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(patchReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Salt & Tide (Final Cut)"))
                .andExpect(jsonPath("$.screeningUrl").value("https://vimeo.com/987654321"))
                .andExpect(jsonPath("$.status").value("DRAFT"));

        // Invalid festival ID
        FilmEntryCreateRequest badFestival = new FilmEntryCreateRequest(
                "Bad Entry", "Syn", Set.of("drama"), filmmaker.getId(), 99999L, "https://vimeo.com/1", null
        );
        mockMvc.perform(post("/api/listings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(badFestival)))
                .andExpect(status().isNotFound());

        // Invalid filmmaker ID
        FilmEntryCreateRequest badOwner = new FilmEntryCreateRequest(
                "Bad Entry", "Syn", Set.of("drama"), 99999L, openFestival.getId(), "https://vimeo.com/1", null
        );
        mockMvc.perform(post("/api/listings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(badOwner)))
                .andExpect(status().isNotFound());

        // Invalid screening URL scheme
        FilmEntryCreateRequest badUrl = new FilmEntryCreateRequest(
                "Bad URL", "Syn", Set.of("drama"), filmmaker.getId(), openFestival.getId(), "ftp://invalid.host/file", null
        );
        mockMvc.perform(post("/api/listings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(badUrl)))
                .andExpect(status().isBadRequest());

        // Malicious posterUrl scheme rejected
        FilmEntryCreateRequest badPosterUrl = new FilmEntryCreateRequest(
                "Bad Poster URL", "Syn", Set.of("drama"), filmmaker.getId(), openFestival.getId(),
                "https://vimeo.com/1", "javascript:alert(1)"
        );
        mockMvc.perform(post("/api/listings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(badPosterUrl)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void uploadPosterValidatesFileTypeAndUpdatesDraft() throws Exception {
        FilmEntry entry = filmEntryRepository.save(FilmEntry.builder()
                .title("Poster Film")
                .synopsis("Syn")
                .tag(Set.of("documentary"))
                .owner(filmmaker)
                .festival(openFestival)
                .screeningUrl("https://vimeo.com/111")
                .status(EntryStatus.DRAFT)
                .build());

        byte[] pngBytes = new byte[]{(byte) 137, 80, 78, 71, 13, 10, 26, 10};
        MockMultipartFile validPng = new MockMultipartFile(
                "file",
                "../../evil-name.png",
                MediaType.IMAGE_PNG_VALUE,
                pngBytes
        );

        String uploadBody = mockMvc.perform(multipart("/api/listings/{id}/poster", entry.getId()).file(validPng))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.posterUrl").value(startsWith("/uploads/posters/poster-" + entry.getId() + "-")))
                .andReturn()
                .getResponse()
                .getContentAsString();

        String posterUrl = objectMapper.readTree(uploadBody).get("posterUrl").asText();

        // Uploaded poster is retrievable via the safe static handler for authenticated callers
        mockMvc.perform(get(posterUrl))
                .andExpect(status().isOk());

        // Path traversal must never serve files outside the upload directory
        mockMvc.perform(get("/uploads/posters/../application.yml"))
                .andExpect(status().is4xxClientError());

        MockMultipartFile badType = new MockMultipartFile(
                "file",
                "script.exe",
                "application/octet-stream",
                "not-an-image".getBytes()
        );

        mockMvc.perform(multipart("/api/listings/{id}/poster", entry.getId()).file(badType))
                .andExpect(status().isBadRequest());

        // Spoofed PNG Content-Type with non-PNG payload bytes must be rejected
        MockMultipartFile spoofedPng = new MockMultipartFile(
                "file",
                "fake.png",
                MediaType.IMAGE_PNG_VALUE,
                "<script>alert(1)</script>".getBytes()
        );
        mockMvc.perform(multipart("/api/listings/{id}/poster", entry.getId()).file(spoofedPng))
                .andExpect(status().isBadRequest());
    }

    @Test
    void submitShortlistAndFreezeEditsAfterSubmission() throws Exception {
        FilmEntry entry = filmEntryRepository.save(FilmEntry.builder()
                .title("River Song")
                .synopsis("Syn")
                .tag(Set.of("documentary"))
                .owner(filmmaker)
                .festival(openFestival)
                .screeningUrl("https://vimeo.com/222")
                .status(EntryStatus.DRAFT)
                .build());

        // Cannot shortlist directly from DRAFT
        mockMvc.perform(post("/api/listings/{id}/shortlist", entry.getId()))
                .andExpect(status().isConflict());

        // Submit succeeds before deadline
        mockMvc.perform(post("/api/listings/{id}/submit", entry.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUBMITTED"))
                .andExpect(jsonPath("$.submittedAt").exists());

        // Re-submitting fails
        mockMvc.perform(post("/api/listings/{id}/submit", entry.getId()))
                .andExpect(status().isConflict());

        // PATCH frozen after submission
        mockMvc.perform(patch("/api/listings/{id}", entry.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new FilmEntryPatchRequest("Tampered", null, null, null))))
                .andExpect(status().isConflict());

        // PUT frozen after submission
        mockMvc.perform(put("/api/listings/{id}", entry.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new FilmEntryReplaceRequest("Tampered", null, null, null))))
                .andExpect(status().isConflict());

        // Poster upload frozen after submission
        MockMultipartFile poster = new MockMultipartFile(
                "file", "cover.png", MediaType.IMAGE_PNG_VALUE, new byte[]{1, 2, 3}
        );
        mockMvc.perform(multipart("/api/listings/{id}/poster", entry.getId()).file(poster))
                .andExpect(status().isConflict());

        // Shortlist succeeds from SUBMITTED
        mockMvc.perform(post("/api/listings/{id}/shortlist", entry.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SHORTLISTED"));
    }

    @Test
    void submitRejectsExpiredDeadlineAndMissingPrerequisites() throws Exception {
        FilmEntry expiredEntry = filmEntryRepository.save(FilmEntry.builder()
                .title("Too Late")
                .synopsis("Syn")
                .tag(Set.of("drama"))
                .owner(filmmaker)
                .festival(expiredFestival)
                .screeningUrl("https://vimeo.com/333")
                .status(EntryStatus.DRAFT)
                .build());

        mockMvc.perform(post("/api/listings/{id}/submit", expiredEntry.getId()))
                .andExpect(status().isConflict());

        FilmEntry noFestival = filmEntryRepository.save(FilmEntry.builder()
                .title("No Festival")
                .synopsis("Syn")
                .tag(Set.of("drama"))
                .owner(filmmaker)
                .screeningUrl("https://vimeo.com/444")
                .status(EntryStatus.DRAFT)
                .build());

        mockMvc.perform(post("/api/listings/{id}/submit", noFestival.getId()))
                .andExpect(status().isBadRequest());

        FilmEntry noScreeningUrl = filmEntryRepository.save(FilmEntry.builder()
                .title("No URL")
                .synopsis("Syn")
                .tag(Set.of("drama"))
                .owner(filmmaker)
                .festival(openFestival)
                .status(EntryStatus.DRAFT)
                .build());

        mockMvc.perform(post("/api/listings/{id}/submit", noScreeningUrl.getId()))
                .andExpect(status().isBadRequest());
    }

    @Test
    void filterSubmissionsByFestivalTagAndStatusExcludesDraftsByDefault() throws Exception {
        filmEntryRepository.save(FilmEntry.builder()
                .title("Draft Doc")
                .synopsis("Syn")
                .tag(Set.of("Documentary"))
                .owner(filmmaker)
                .festival(openFestival)
                .screeningUrl("https://vimeo.com/1")
                .status(EntryStatus.DRAFT)
                .build());

        filmEntryRepository.save(FilmEntry.builder()
                .title("Submitted Doc")
                .synopsis("Syn")
                .tag(Set.of("Documentary", "short-film"))
                .owner(filmmaker)
                .festival(openFestival)
                .screeningUrl("https://vimeo.com/2")
                .status(EntryStatus.SUBMITTED)
                .submittedAt(Instant.now())
                .build());

        filmEntryRepository.save(FilmEntry.builder()
                .title("Shortlisted Fiction")
                .synopsis("Syn")
                .tag(Set.of("fiction"))
                .owner(filmmaker)
                .festival(openFestival)
                .screeningUrl("https://vimeo.com/3")
                .status(EntryStatus.SHORTLISTED)
                .submittedAt(Instant.now())
                .build());

        // Default organizer submissions view excludes DRAFT
        mockMvc.perform(get("/api/listings/submissions").param("festivalId", openFestival.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.content[*].title", containsInAnyOrder("Submitted Doc", "Shortlisted Fiction")));

        // Filter by status and case-insensitive tag
        mockMvc.perform(get("/api/listings/submissions")
                        .param("festivalId", openFestival.getId().toString())
                        .param("status", "SUBMITTED")
                        .param("tag", "DOCUMENTARY"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].title").value("Submitted Doc"));

        // Festival entries endpoint returns all entries for the festival
        mockMvc.perform(get("/api/festivals/{festivalId}/entries", openFestival.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)));

        // Unknown festival returns 404
        mockMvc.perform(get("/api/listings/submissions").param("festivalId", "99999"))
                .andExpect(status().isNotFound());
    }
}
