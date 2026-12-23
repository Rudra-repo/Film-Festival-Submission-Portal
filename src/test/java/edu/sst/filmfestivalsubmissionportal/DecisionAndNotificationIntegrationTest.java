package edu.sst.filmfestivalsubmissionportal;

import com.fasterxml.jackson.databind.ObjectMapper;
import edu.sst.filmfestivalsubmissionportal.dto.request.DecisionCreateRequest;
import edu.sst.filmfestivalsubmissionportal.dto.request.DecisionUpdateRequest;
import edu.sst.filmfestivalsubmissionportal.dto.request.JuryReviewUpdateRequest;
import edu.sst.filmfestivalsubmissionportal.dto.request.LoginRequest;
import edu.sst.filmfestivalsubmissionportal.dto.request.ReviewAssignmentCreateRequest;
import edu.sst.filmfestivalsubmissionportal.entity.Festival;
import edu.sst.filmfestivalsubmissionportal.entity.FilmEntry;
import edu.sst.filmfestivalsubmissionportal.entity.FilmmakerProfile;
import edu.sst.filmfestivalsubmissionportal.entity.JuryReview;
import edu.sst.filmfestivalsubmissionportal.entity.ReviewAssignment;
import edu.sst.filmfestivalsubmissionportal.entity.User;
import edu.sst.filmfestivalsubmissionportal.enums.AssignmentStatus;
import edu.sst.filmfestivalsubmissionportal.enums.DecisionOutcome;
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
import org.springframework.test.web.servlet.MvcResult;

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class DecisionAndNotificationIntegrationTest {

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

    private FilmmakerProfile profileOne;
    private FilmmakerProfile profileTwo;
    private FilmEntry shortlistedEntry;
    private FilmEntry submittedEntryTwo;
    private FilmEntry draftEntry;
    private JuryReview reviewOne;
    private String organizerToken;
    private String reviewerToken;
    private String filmmakerOneToken;
    private String filmmakerTwoToken;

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

        profileOne = filmmakerProfileRepository.save(FilmmakerProfile.builder()
                .name("Filmmaker One")
                .email("f1@example.com")
                .bio("Bio 1")
                .tag(Set.of("documentary"))
                .build());

        profileTwo = filmmakerProfileRepository.save(FilmmakerProfile.builder()
                .name("Filmmaker Two")
                .email("f2@example.com")
                .bio("Bio 2")
                .tag(Set.of("fiction"))
                .build());

        Festival festival = festivalRepository.save(Festival.builder()
                .name("Grand Finale Fest")
                .description("Final selection showcase")
                .submissionDeadline(Instant.now().plus(7, ChronoUnit.DAYS))
                .startDate(LocalDate.now().plusDays(14))
                .endDate(LocalDate.now().plusDays(20))
                .status(FestivalStatus.OPEN)
                .build());

        shortlistedEntry = filmEntryRepository.save(FilmEntry.builder()
                .title("Quiet Horizon")
                .synopsis("Syn 1")
                .tag(Set.of("documentary"))
                .owner(profileOne)
                .festival(festival)
                .screeningUrl("https://vimeo.com/101")
                .status(EntryStatus.SHORTLISTED)
                .submittedAt(Instant.now())
                .build());

        submittedEntryTwo = filmEntryRepository.save(FilmEntry.builder()
                .title("Neon Drift")
                .synopsis("Syn 2")
                .tag(Set.of("fiction"))
                .owner(profileTwo)
                .festival(festival)
                .screeningUrl("https://vimeo.com/102")
                .status(EntryStatus.SUBMITTED)
                .submittedAt(Instant.now())
                .build());

        draftEntry = filmEntryRepository.save(FilmEntry.builder()
                .title("Work In Progress")
                .synopsis("Draft")
                .tag(Set.of("short-film"))
                .owner(profileOne)
                .festival(festival)
                .status(EntryStatus.DRAFT)
                .build());

        saveUser("org@example.com", "OrgPass123!", UserRole.ORGANIZER, null);
        User reviewer = saveUser("rev@example.com", "RevPass123!", UserRole.REVIEWER, null);
        saveUser("f1@example.com", "FilmPass123!", UserRole.FILMMAKER, profileOne);
        saveUser("f2@example.com", "FilmPass123!", UserRole.FILMMAKER, profileTwo);

        ReviewAssignment assignment = reviewAssignmentRepository.save(ReviewAssignment.builder()
                .entry(shortlistedEntry)
                .reviewer(reviewer)
                .status(AssignmentStatus.COMPLETED)
                .build());

        reviewOne = juryReviewRepository.save(JuryReview.builder()
                .assignment(assignment)
                .score(8)
                .notes("CONFIDENTIAL-JURY-NOTE-123")
                .build());

        organizerToken = login("org@example.com", "OrgPass123!");
        reviewerToken = login("rev@example.com", "RevPass123!");
        filmmakerOneToken = login("f1@example.com", "FilmPass123!");
        filmmakerTwoToken = login("f2@example.com", "FilmPass123!");
    }

    @Test
    void draftDecisionLifecyclePrivacyAndRoleEnforcement() throws Exception {
        // Cannot create decision for DRAFT film entry -> 409
        mockMvc.perform(post("/api/decisions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + organizerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new DecisionCreateRequest(draftEntry.getId(), DecisionOutcome.DECLINED, "Too early"))))
                .andExpect(status().isConflict());

        // Filmmaker and Reviewer cannot create decisions -> 403
        mockMvc.perform(post("/api/decisions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + filmmakerOneToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new DecisionCreateRequest(shortlistedEntry.getId(), DecisionOutcome.SELECTED, "Self pick"))))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/decisions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + reviewerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new DecisionCreateRequest(shortlistedEntry.getId(), DecisionOutcome.SELECTED, "Pick"))))
                .andExpect(status().isForbidden());

        // Organizer creates DRAFT decision
        long decisionId = createDraftDecision(shortlistedEntry.getId(), DecisionOutcome.DECLINED, "Initial note");

        // Duplicate decision for same entry -> 409
        mockMvc.perform(post("/api/decisions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + organizerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new DecisionCreateRequest(shortlistedEntry.getId(), DecisionOutcome.SELECTED, "Dup"))))
                .andExpect(status().isConflict());

        // Organizer updates DRAFT decision
        mockMvc.perform(put("/api/decisions/{id}", decisionId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + organizerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new DecisionUpdateRequest(DecisionOutcome.SELECTED, "Selected for main slate"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("SELECTED"))
                .andExpect(jsonPath("$.publicationStatus").value("DRAFT"))
                .andExpect(jsonPath("$.publishedAt").value(nullValue()));

        // Draft decision generates zero notifications
        assertThat(notificationRepository.count()).isZero();

        // Filmmaker cannot view unpublished decision -> 403
        mockMvc.perform(get("/api/decisions/{id}", decisionId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + filmmakerOneToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/decisions/entry/{entryId}", shortlistedEntry.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + filmmakerOneToken))
                .andExpect(status().isForbidden());

        // Reviewer can still edit review before publication
        mockMvc.perform(put("/api/reviews/{id}", reviewOne.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + reviewerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new JuryReviewUpdateRequest(9, "Updated before publish"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.score").value(9))
                .andExpect(jsonPath("$.locked").value(false));
    }

    @Test
    void publishSelectedAndDeclinedLocksReviewsCreatesSingleNotificationAndProtectsPrivacy() throws Exception {
        long selectedDecisionId = createDraftDecision(
                shortlistedEntry.getId(), DecisionOutcome.SELECTED, "Congratulations!"
        );
        long declinedDecisionId = createDraftDecision(
                submittedEntryTwo.getId(), DecisionOutcome.DECLINED, "Thank you for submitting."
        );

        // Publish SELECTED decision
        mockMvc.perform(post("/api/decisions/{id}/publish", selectedDecisionId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + organizerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.publicationStatus").value("PUBLISHED"))
                .andExpect(jsonPath("$.outcome").value("SELECTED"))
                .andExpect(jsonPath("$.publishedAt").exists());

        // Publish DECLINED decision
        mockMvc.perform(post("/api/decisions/{id}/publish", declinedDecisionId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + organizerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.publicationStatus").value("PUBLISHED"))
                .andExpect(jsonPath("$.outcome").value("DECLINED"))
                .andExpect(jsonPath("$.publishedAt").exists());

        // Repeated publication returns 409 and never creates duplicate notifications
        mockMvc.perform(post("/api/decisions/{id}/publish", selectedDecisionId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + organizerToken))
                .andExpect(status().isConflict());

        assertThat(notificationRepository.count()).isEqualTo(2);

        // Published decision cannot be modified -> 409
        mockMvc.perform(put("/api/decisions/{id}", selectedDecisionId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + organizerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new DecisionUpdateRequest(DecisionOutcome.DECLINED, "Too late"))))
                .andExpect(status().isConflict());

        // Owning filmmaker can view published decision; other filmmaker cannot
        mockMvc.perform(get("/api/decisions/{id}", selectedDecisionId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + filmmakerOneToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("SELECTED"));

        mockMvc.perform(get("/api/decisions/{id}", selectedDecisionId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + filmmakerTwoToken))
                .andExpect(status().isForbidden());

        // Cannot assign a new reviewer after decision is published -> 409
        User extraReviewer = saveUser("rev2@example.com", "RevPass123!", UserRole.REVIEWER, null);
        mockMvc.perform(post("/api/assignments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + organizerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new ReviewAssignmentCreateRequest(shortlistedEntry.getId(), extraReviewer.getId())
                        )))
                .andExpect(status().isConflict());

        // Jury review is now locked — reviewer cannot edit it
        mockMvc.perform(put("/api/reviews/{id}", reviewOne.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + reviewerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new JuryReviewUpdateRequest(2, "Post-publish edit"))))
                .andExpect(status().isConflict());

        // Organizer can still read locked review
        mockMvc.perform(get("/api/reviews/{id}", reviewOne.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + organizerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.locked").value(true))
                .andExpect(jsonPath("$.lockedAt").exists())
                .andExpect(jsonPath("$.score").value(8));

        // Filmmaker still cannot access internal jury review after publication
        mockMvc.perform(get("/api/reviews/{id}", reviewOne.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + filmmakerOneToken))
                .andExpect(status().isForbidden());

        // Notification list & confidentiality (no internal jury note leaked)
        String notifBody = mockMvc.perform(get("/api/notifications/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + filmmakerOneToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].read").value(false))
                .andExpect(jsonPath("$[0].message", not(containsString("CONFIDENTIAL-JURY-NOTE-123"))))
                .andReturn()
                .getResponse()
                .getContentAsString();

        long notifOneId = objectMapper.readTree(notifBody).get(0).get("id").asLong();

        // Filmmaker 2 cannot mark Filmmaker 1's notification as read -> 403
        mockMvc.perform(patch("/api/notifications/{id}/read", notifOneId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + filmmakerTwoToken))
                .andExpect(status().isForbidden());

        // Filmmaker 1 marks own notification read
        mockMvc.perform(patch("/api/notifications/{id}/read", notifOneId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + filmmakerOneToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.read").value(true))
                .andExpect(jsonPath("$.readAt").exists());

        // Unread list for Filmmaker 1 is now empty, while Filmmaker 2 still has 1 unread
        mockMvc.perform(get("/api/notifications/me/unread")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + filmmakerOneToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        mockMvc.perform(get("/api/notifications/me/unread")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + filmmakerTwoToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));

        // Read-all for Filmmaker 2 marks only Filmmaker 2's notification
        mockMvc.perform(patch("/api/notifications/me/read-all")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + filmmakerTwoToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.updatedCount").value(1));

        // Organizer & Reviewer cannot access filmmaker notification endpoints
        mockMvc.perform(get("/api/notifications/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + organizerToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/notifications/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + reviewerToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void concurrentPublishRequestsProduceExactlyOneNotification() throws Exception {
        long decisionId = createDraftDecision(shortlistedEntry.getId(), DecisionOutcome.SELECTED, "Final");

        int threadCount = 2;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch ready = new CountDownLatch(threadCount);
        CountDownLatch start = new CountDownLatch(1);

        try {
            Future<MvcResult> first = executor.submit(() -> {
                ready.countDown();
                start.await(5, TimeUnit.SECONDS);
                return mockMvc.perform(post("/api/decisions/{id}/publish", decisionId)
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + organizerToken))
                        .andReturn();
            });
            Future<MvcResult> second = executor.submit(() -> {
                ready.countDown();
                start.await(5, TimeUnit.SECONDS);
                return mockMvc.perform(post("/api/decisions/{id}/publish", decisionId)
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + organizerToken))
                        .andReturn();
            });

            ready.await(5, TimeUnit.SECONDS);
            start.countDown();

            List<Integer> statuses = List.of(
                    first.get(10, TimeUnit.SECONDS).getResponse().getStatus(),
                    second.get(10, TimeUnit.SECONDS).getResponse().getStatus()
            );

            assertThat(statuses).containsExactlyInAnyOrder(200, 409);
            assertThat(notificationRepository.count()).isEqualTo(1);
        } finally {
            executor.shutdownNow();
        }
    }

    private long createDraftDecision(Long entryId, DecisionOutcome outcome, String remarks) throws Exception {
        String body = mockMvc.perform(post("/api/decisions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + organizerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new DecisionCreateRequest(entryId, outcome, remarks))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.publicationStatus").value("DRAFT"))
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
