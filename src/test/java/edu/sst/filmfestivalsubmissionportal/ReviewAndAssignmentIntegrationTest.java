package edu.sst.filmfestivalsubmissionportal;

import com.fasterxml.jackson.databind.ObjectMapper;
import edu.sst.filmfestivalsubmissionportal.dto.request.JuryReviewCreateRequest;
import edu.sst.filmfestivalsubmissionportal.dto.request.JuryReviewUpdateRequest;
import edu.sst.filmfestivalsubmissionportal.dto.request.LoginRequest;
import edu.sst.filmfestivalsubmissionportal.dto.request.ReviewAssignmentCreateRequest;
import edu.sst.filmfestivalsubmissionportal.entity.Festival;
import edu.sst.filmfestivalsubmissionportal.entity.FilmEntry;
import edu.sst.filmfestivalsubmissionportal.entity.FilmmakerProfile;
import edu.sst.filmfestivalsubmissionportal.entity.User;
import edu.sst.filmfestivalsubmissionportal.enums.EntryStatus;
import edu.sst.filmfestivalsubmissionportal.enums.FestivalStatus;
import edu.sst.filmfestivalsubmissionportal.enums.UserRole;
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
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ReviewAndAssignmentIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JuryReviewRepository juryReviewRepository;

    @Autowired
    private DecisionRepository decisionRepository;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private ReviewAssignmentRepository reviewAssignmentRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private FilmEntryRepository filmEntryRepository;

    @Autowired
    private FestivalRepository festivalRepository;

    @Autowired
    private FilmmakerProfileRepository filmmakerProfileRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private User organizer;
    private User reviewerOne;
    private User reviewerTwo;
    private User filmmakerUser;
    private FilmEntry submittedEntry;
    private FilmEntry draftEntry;
    private String organizerToken;
    private String reviewerOneToken;
    private String reviewerTwoToken;
    private String filmmakerToken;

    @BeforeEach
    void setUp() throws Exception {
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

        FilmmakerProfile profile = filmmakerProfileRepository.save(FilmmakerProfile.builder()
                .name("Meera Nair")
                .email("meera@example.com")
                .bio("Director")
                .tag(Set.of("documentary"))
                .build());

        Festival festival = festivalRepository.save(Festival.builder()
                .name("Jury Test Fest")
                .description("Desc")
                .submissionDeadline(Instant.now().plus(7, ChronoUnit.DAYS))
                .startDate(LocalDate.now().plusDays(14))
                .endDate(LocalDate.now().plusDays(20))
                .status(FestivalStatus.OPEN)
                .build());

        submittedEntry = filmEntryRepository.save(FilmEntry.builder()
                .title("Monsoon Frame")
                .synopsis("Syn")
                .tag(Set.of("documentary"))
                .owner(profile)
                .festival(festival)
                .screeningUrl("https://vimeo.com/555")
                .status(EntryStatus.SUBMITTED)
                .submittedAt(Instant.now())
                .build());

        draftEntry = filmEntryRepository.save(FilmEntry.builder()
                .title("Unfinished Draft")
                .synopsis("Syn")
                .tag(Set.of("short-film"))
                .owner(profile)
                .festival(festival)
                .status(EntryStatus.DRAFT)
                .build());

        organizer = saveUser("org@example.com", "OrgPass123!", UserRole.ORGANIZER, null);
        reviewerOne = saveUser("rev1@example.com", "RevPass123!", UserRole.REVIEWER, null);
        reviewerTwo = saveUser("rev2@example.com", "RevPass123!", UserRole.REVIEWER, null);
        filmmakerUser = saveUser("meera@example.com", "FilmPass123!", UserRole.FILMMAKER, profile);

        organizerToken = login("org@example.com", "OrgPass123!");
        reviewerOneToken = login("rev1@example.com", "RevPass123!");
        reviewerTwoToken = login("rev2@example.com", "RevPass123!");
        filmmakerToken = login("meera@example.com", "FilmPass123!");
    }

    @Test
    void organizerAssignsSubmittedFilmAndRejectsInvalidAssignments() throws Exception {
        // Valid assignment
        ReviewAssignmentCreateRequest valid = new ReviewAssignmentCreateRequest(
                submittedEntry.getId(), reviewerOne.getId()
        );
        mockMvc.perform(post("/api/assignments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + organizerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(valid)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.entryId").value(submittedEntry.getId()))
                .andExpect(jsonPath("$.reviewerId").value(reviewerOne.getId()))
                .andExpect(jsonPath("$.status").value("ASSIGNED"))
                .andExpect(jsonPath("$.screeningUrl").value("https://vimeo.com/555"));

        // Duplicate assignment -> 409
        mockMvc.perform(post("/api/assignments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + organizerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(valid)))
                .andExpect(status().isConflict());

        // Assigning FILMMAKER as reviewer -> 400
        ReviewAssignmentCreateRequest wrongRole = new ReviewAssignmentCreateRequest(
                submittedEntry.getId(), filmmakerUser.getId()
        );
        mockMvc.perform(post("/api/assignments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + organizerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(wrongRole)))
                .andExpect(status().isBadRequest());

        // Assigning DRAFT entry -> 409
        ReviewAssignmentCreateRequest draftAssign = new ReviewAssignmentCreateRequest(
                draftEntry.getId(), reviewerOne.getId()
        );
        mockMvc.perform(post("/api/assignments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + organizerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(draftAssign)))
                .andExpect(status().isConflict());
    }

    @Test
    void reviewerAssignmentVisibilityAndIsolation() throws Exception {
        long assignmentId = assignFilm(submittedEntry.getId(), reviewerOne.getId());

        // Reviewer 1 sees own assignment
        mockMvc.perform(get("/api/assignments/reviewer/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + reviewerOneToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(assignmentId));

        mockMvc.perform(get("/api/assignments/{id}", assignmentId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + reviewerOneToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reviewerEmail").value("rev1@example.com"));

        // Reviewer 2 cannot see Reviewer 1's assignment
        mockMvc.perform(get("/api/assignments/reviewer/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + reviewerTwoToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        mockMvc.perform(get("/api/assignments/{id}", assignmentId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + reviewerTwoToken))
                .andExpect(status().isForbidden());

        // Filmmaker cannot access assignments
        mockMvc.perform(get("/api/assignments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + filmmakerToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/assignments/entry/{entryId}", submittedEntry.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + filmmakerToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void reviewerScoresAssignedFilmUpdatesWithoutDuplicateAndEnforcesRangeAndOwnership() throws Exception {
        long assignmentId = assignFilm(submittedEntry.getId(), reviewerOne.getId());

        // Score below 1 -> 400
        mockMvc.perform(post("/api/reviews")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + reviewerOneToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new JuryReviewCreateRequest(assignmentId, 0, "Too low"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.score").exists());

        // Score above 10 -> 400
        mockMvc.perform(post("/api/reviews")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + reviewerOneToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new JuryReviewCreateRequest(assignmentId, 11, "Too high"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.score").exists());

        // Unassigned reviewer cannot submit score -> 403
        mockMvc.perform(post("/api/reviews")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + reviewerTwoToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new JuryReviewCreateRequest(assignmentId, 7, "Unauthorized"))))
                .andExpect(status().isForbidden());

        // Assigned reviewer submits valid score -> 201 and assignment becomes COMPLETED
        String body = mockMvc.perform(post("/api/reviews")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + reviewerOneToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new JuryReviewCreateRequest(assignmentId, 8, "Strong visuals"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.assignmentId").value(assignmentId))
                .andExpect(jsonPath("$.score").value(8))
                .andExpect(jsonPath("$.notes").value("Strong visuals"))
                .andExpect(jsonPath("$.reviewerId").value(reviewerOne.getId()))
                .andReturn()
                .getResponse()
                .getContentAsString();

        long reviewId = objectMapper.readTree(body).get("id").asLong();
        assertThat(reviewAssignmentRepository.findById(assignmentId).orElseThrow().getStatus().name())
                .isEqualTo("COMPLETED");

        // Duplicate POST for same assignment -> 409
        mockMvc.perform(post("/api/reviews")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + reviewerOneToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new JuryReviewCreateRequest(assignmentId, 9, "Duplicate"))))
                .andExpect(status().isConflict());

        // Update via PUT modifies existing review in place (count remains 1)
        mockMvc.perform(put("/api/reviews/{id}", reviewId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + reviewerOneToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new JuryReviewUpdateRequest(9, "Revised after second watch"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(reviewId))
                .andExpect(jsonPath("$.score").value(9))
                .andExpect(jsonPath("$.notes").value("Revised after second watch"));

        assertThat(juryReviewRepository.count()).isEqualTo(1);

        // Reviewer 2 cannot read or modify Reviewer 1's review -> 403
        mockMvc.perform(get("/api/reviews/{id}", reviewId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + reviewerTwoToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/reviews/{id}", reviewId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + reviewerTwoToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new JuryReviewUpdateRequest(1, "Sabotage"))))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/reviews/entry/{entryId}", submittedEntry.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + reviewerTwoToken))
                .andExpect(status().isForbidden());

        // Organizer can read reviews across all review read endpoints
        mockMvc.perform(get("/api/reviews/{id}", reviewId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + organizerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.score").value(9));

        mockMvc.perform(get("/api/reviews/assignment/{assignmentId}", assignmentId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + organizerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(reviewId));

        mockMvc.perform(get("/api/reviews/entry/{entryId}", submittedEntry.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + organizerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].score").value(9));

        // Filmmaker cannot read unpublished jury reviews -> 403
        mockMvc.perform(get("/api/reviews/{id}", reviewId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + filmmakerToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/reviews/assignment/{assignmentId}", assignmentId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + filmmakerToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/reviews/entry/{entryId}", submittedEntry.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + filmmakerToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void anonymousRequestsReturn401() throws Exception {
        mockMvc.perform(get("/api/assignments")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/assignments/reviewer/me")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/reviews")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/reviews/entry/" + submittedEntry.getId()))
                .andExpect(status().isUnauthorized());
    }

    private long assignFilm(Long entryId, Long reviewerId) throws Exception {
        String body = mockMvc.perform(post("/api/assignments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + organizerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ReviewAssignmentCreateRequest(entryId, reviewerId))))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return objectMapper.readTree(body).get("id").asLong();
    }

    private User saveUser(String email, String rawPassword, UserRole role, FilmmakerProfile profile) {
        return userRepository.save(User.builder()
                .email(email)
                .passwordHash(passwordEncoder.encode(rawPassword))
                .role(role)
                .enabled(true)
                .profile(profile)
                .build());
    }

    private String login(String email, String password) throws Exception {
        String body = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest(email, password))))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return objectMapper.readTree(body).get("accessToken").asText();
    }
}
