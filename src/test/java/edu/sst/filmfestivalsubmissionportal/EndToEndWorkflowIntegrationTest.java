package edu.sst.filmfestivalsubmissionportal;

import com.fasterxml.jackson.databind.ObjectMapper;
import edu.sst.filmfestivalsubmissionportal.dto.request.DecisionCreateRequest;
import edu.sst.filmfestivalsubmissionportal.dto.request.FestivalCreateRequest;
import edu.sst.filmfestivalsubmissionportal.dto.request.FilmEntryCreateRequest;
import edu.sst.filmfestivalsubmissionportal.dto.request.FilmmakerRegisterRequest;
import edu.sst.filmfestivalsubmissionportal.dto.request.JuryReviewCreateRequest;
import edu.sst.filmfestivalsubmissionportal.dto.request.JuryReviewUpdateRequest;
import edu.sst.filmfestivalsubmissionportal.dto.request.LoginRequest;
import edu.sst.filmfestivalsubmissionportal.dto.request.ReviewAssignmentCreateRequest;
import edu.sst.filmfestivalsubmissionportal.entity.User;
import edu.sst.filmfestivalsubmissionportal.enums.DecisionOutcome;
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
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class EndToEndWorkflowIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private DecisionRepository decisionRepository;

    @Autowired
    private JuryReviewRepository juryReviewRepository;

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
    }

    @Test
    void openApiDocumentationIsAccessibleAndIncludesBearerSecurityScheme() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.openapi").exists())
                .andExpect(jsonPath("$.info.title").value("Film Festival Submission Portal API"))
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.type").value("http"))
                .andExpect(jsonPath("$.paths['/api/profiles']").exists())
                .andExpect(jsonPath("$.paths['/api/listings']").exists())
                .andExpect(jsonPath("$.paths['/api/decisions/{id}/publish']").exists())
                .andExpect(jsonPath("$.paths['/api/notifications/me']").exists());
    }

    @Test
    void completeTwelveStepPortalAcceptanceWorkflowAndViaDtoPagination() throws Exception {
        // Seed organizer and two reviewers (no public signup for privileged roles)
        saveUser("org@e2e.local", "OrgPass123!", UserRole.ORGANIZER);
        User assignedReviewer = saveUser("rev1@e2e.local", "RevPass123!", UserRole.REVIEWER);
        saveUser("rev2@e2e.local", "RevPass123!", UserRole.REVIEWER);

        String organizerToken = login("org@e2e.local", "OrgPass123!");
        String reviewerOneToken = login("rev1@e2e.local", "RevPass123!");
        String reviewerTwoToken = login("rev2@e2e.local", "RevPass123!");

        // 1. Filmmaker registers and logs in
        mockMvc.perform(post("/api/auth/register/filmmaker")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new FilmmakerRegisterRequest(
                                "Priya Sharma",
                                "priya@e2e.local",
                                "FilmPass123!",
                                "Documentary filmmaker",
                                Set.of("Documentary")
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.user.role").value("FILMMAKER"));

        String filmmakerToken = login("priya@e2e.local", "FilmPass123!");

        // 3a. Organizer creates a festival
        String festBody = mockMvc.perform(post("/api/festivals")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + organizerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new FestivalCreateRequest(
                                "Coastal Doc Festival",
                                "Independent documentary festival",
                                Instant.now().plus(14, ChronoUnit.DAYS),
                                LocalDate.now().plusDays(20),
                                LocalDate.now().plusDays(25),
                                FestivalStatus.OPEN
                        ))))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        long festivalId = objectMapper.readTree(festBody).get("id").asLong();

        // 2. Filmmaker creates and submits a documentary
        String entryBody = mockMvc.perform(post("/api/listings")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + filmmakerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new FilmEntryCreateRequest(
                                "Tides of Silence",
                                "A documentary along the Malabar coast",
                                Set.of("Documentary", "feature"),
                                null,
                                festivalId,
                                "https://vimeo.com/900001",
                                null
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andReturn()
                .getResponse()
                .getContentAsString();
        long entryId = objectMapper.readTree(entryBody).get("id").asLong();

        mockMvc.perform(post("/api/listings/{id}/submit", entryId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + filmmakerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUBMITTED"));

        // Verify VIA_DTO pagination structure on organizer submissions endpoint
        mockMvc.perform(get("/api/listings/submissions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + organizerToken)
                        .param("festivalId", String.valueOf(festivalId))
                        .param("page", "0")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.page.size").value(10))
                .andExpect(jsonPath("$.page.number").value(0))
                .andExpect(jsonPath("$.page.totalElements").value(1))
                .andExpect(jsonPath("$.page.totalPages").value(1));

        // 3b. Organizer assigns reviewer 1
        String assignBody = mockMvc.perform(post("/api/assignments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + organizerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new ReviewAssignmentCreateRequest(entryId, assignedReviewer.getId())
                        )))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        long assignmentId = objectMapper.readTree(assignBody).get("id").asLong();

        // 11. Unassigned reviewer cannot access or score the entry
        mockMvc.perform(get("/api/assignments/{id}", assignmentId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + reviewerTwoToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/reviews")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + reviewerTwoToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new JuryReviewCreateRequest(assignmentId, 5, "Should fail")
                        )))
                .andExpect(status().isForbidden());

        // 4. Assigned reviewer submits score and notes
        String reviewBody = mockMvc.perform(post("/api/reviews")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + reviewerOneToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new JuryReviewCreateRequest(assignmentId, 9, "SECRET-JURY-COMMENT")
                        )))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.locked").value(false))
                .andReturn()
                .getResponse()
                .getContentAsString();
        long reviewId = objectMapper.readTree(reviewBody).get("id").asLong();

        // 5. Organizer creates and publishes decision
        String decisionBody = mockMvc.perform(post("/api/decisions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + organizerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new DecisionCreateRequest(entryId, DecisionOutcome.SELECTED, "Official selection")
                        )))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.publicationStatus").value("DRAFT"))
                .andReturn()
                .getResponse()
                .getContentAsString();
        long decisionId = objectMapper.readTree(decisionBody).get("id").asLong();

        mockMvc.perform(post("/api/decisions/{id}/publish", decisionId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + organizerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.publicationStatus").value("PUBLISHED"));

        // 10. Repeated publication does not create another notification
        mockMvc.perform(post("/api/decisions/{id}/publish", decisionId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + organizerToken))
                .andExpect(status().isConflict());
        assertThat(notificationRepository.count()).isEqualTo(1);

        // 6. Filmmaker receives notification without internal jury comments
        mockMvc.perform(get("/api/notifications/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + filmmakerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].message", not(containsString("SECRET-JURY-COMMENT"))));

        // 7. Filmmaker can view published decision
        mockMvc.perform(get("/api/decisions/entry/{entryId}", entryId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + filmmakerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("SELECTED"));

        // 8. Filmmaker cannot view internal jury reviews
        mockMvc.perform(get("/api/reviews/{id}", reviewId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + filmmakerToken))
                .andExpect(status().isForbidden());

        // 9. Reviewer cannot modify review after publication
        mockMvc.perform(put("/api/reviews/{id}", reviewId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + reviewerOneToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new JuryReviewUpdateRequest(4, "Late edit"))))
                .andExpect(status().isConflict());

        // 12. Organizer and Reviewer cannot access filmmaker-only notification endpoints
        mockMvc.perform(get("/api/notifications/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + organizerToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/notifications/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + reviewerOneToken))
                .andExpect(status().isForbidden());
    }

    private User saveUser(String email, String rawPassword, UserRole role) {
        return userRepository.save(User.builder()
                .email(email)
                .passwordHash(passwordEncoder.encode(rawPassword))
                .role(role)
                .enabled(true)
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
