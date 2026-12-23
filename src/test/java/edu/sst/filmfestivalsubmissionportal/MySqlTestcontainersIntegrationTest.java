package edu.sst.filmfestivalsubmissionportal;

import edu.sst.filmfestivalsubmissionportal.dto.request.DecisionUpdateRequest;
import edu.sst.filmfestivalsubmissionportal.dto.request.FilmEntryPatchRequest;
import edu.sst.filmfestivalsubmissionportal.dto.request.FilmEntryReplaceRequest;
import edu.sst.filmfestivalsubmissionportal.dto.request.JuryReviewCreateRequest;
import edu.sst.filmfestivalsubmissionportal.dto.request.JuryReviewUpdateRequest;
import edu.sst.filmfestivalsubmissionportal.entity.Decision;
import edu.sst.filmfestivalsubmissionportal.entity.Festival;
import edu.sst.filmfestivalsubmissionportal.entity.FilmEntry;
import edu.sst.filmfestivalsubmissionportal.entity.FilmmakerProfile;
import edu.sst.filmfestivalsubmissionportal.entity.JuryReview;
import edu.sst.filmfestivalsubmissionportal.entity.ReviewAssignment;
import edu.sst.filmfestivalsubmissionportal.entity.User;
import edu.sst.filmfestivalsubmissionportal.enums.AssignmentStatus;
import edu.sst.filmfestivalsubmissionportal.enums.DecisionOutcome;
import edu.sst.filmfestivalsubmissionportal.enums.DecisionPublicationStatus;
import edu.sst.filmfestivalsubmissionportal.enums.EntryStatus;
import edu.sst.filmfestivalsubmissionportal.enums.FestivalStatus;
import edu.sst.filmfestivalsubmissionportal.enums.UserRole;
import edu.sst.filmfestivalsubmissionportal.exception.InvalidStateTransitionException;
import edu.sst.filmfestivalsubmissionportal.repository.DecisionRepository;
import edu.sst.filmfestivalsubmissionportal.repository.FestivalRepository;
import edu.sst.filmfestivalsubmissionportal.repository.FilmEntryRepository;
import edu.sst.filmfestivalsubmissionportal.repository.FilmmakerProfileRepository;
import edu.sst.filmfestivalsubmissionportal.repository.JuryReviewRepository;
import edu.sst.filmfestivalsubmissionportal.repository.NotificationRepository;
import edu.sst.filmfestivalsubmissionportal.repository.ReviewAssignmentRepository;
import edu.sst.filmfestivalsubmissionportal.repository.UserRepository;
import edu.sst.filmfestivalsubmissionportal.security.UserPrincipal;
import edu.sst.filmfestivalsubmissionportal.service.DecisionService;
import edu.sst.filmfestivalsubmissionportal.service.FilmEntryService;
import edu.sst.filmfestivalsubmissionportal.service.JuryReviewService;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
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
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Real MySQL 8.4 Testcontainers verification of Flyway V1-V6, InnoDB constraints,
 * and concurrent row-locked decision publication / review operations. Automatically
 * skipped when Docker is unavailable locally; executes on Docker-enabled CI runners.
 */
@SpringBootTest
@ActiveProfiles("test")
@Testcontainers(disabledWithoutDocker = true)
class MySqlTestcontainersIntegrationTest {

    @Container
    @ServiceConnection
    static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.4");

    @Autowired
    private Flyway flyway;

    @Autowired
    private DecisionService decisionService;

    @Autowired
    private FilmEntryService filmEntryService;

    @Autowired
    private JuryReviewService juryReviewService;

    @Value("${app.storage.upload-dir}")
    private String uploadDir;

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

    private User organizer;
    private User reviewer;
    private User filmmaker;
    private FilmmakerProfile profile;
    private Festival festival;
    private FilmEntry entry;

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

        profile = filmmakerProfileRepository.save(FilmmakerProfile.builder()
                .name("MySQL Director")
                .email("mysql-dir@example.com")
                .bio("Bio")
                .tag(Set.of("documentary"))
                .build());

        organizer = userRepository.save(User.builder()
                .email("mysql-org@example.com")
                .passwordHash("hashed")
                .role(UserRole.ORGANIZER)
                .enabled(true)
                .build());

        reviewer = userRepository.save(User.builder()
                .email("mysql-rev@example.com")
                .passwordHash("hashed")
                .role(UserRole.REVIEWER)
                .enabled(true)
                .build());

        filmmaker = userRepository.save(User.builder()
                .email("mysql-dir@example.com")
                .passwordHash("hashed")
                .role(UserRole.FILMMAKER)
                .enabled(true)
                .profile(profile)
                .build());

        festival = festivalRepository.save(Festival.builder()
                .name("MySQL Fest")
                .description("Container test")
                .submissionDeadline(Instant.now().plus(7, ChronoUnit.DAYS))
                .startDate(LocalDate.now().plusDays(14))
                .endDate(LocalDate.now().plusDays(20))
                .status(FestivalStatus.OPEN)
                .build());

        entry = filmEntryRepository.save(FilmEntry.builder()
                .title("InnoDB Chronicle")
                .synopsis("Syn")
                .tag(Set.of("documentary"))
                .owner(profile)
                .festival(festival)
                .screeningUrl("https://vimeo.com/888")
                .status(EntryStatus.SHORTLISTED)
                .submittedAt(Instant.now())
                .build());
    }

    @Test
    void flywayV1ToV6AppliedConstraintsEnforcedAndConcurrentPublishSafe() throws Exception {
        assertThat(flyway.info().applied()).hasSize(6);

        ReviewAssignment assignment = reviewAssignmentRepository.saveAndFlush(ReviewAssignment.builder()
                .entry(entry)
                .reviewer(reviewer)
                .status(AssignmentStatus.ASSIGNED)
                .build());

        // Composite unique constraint on (entry_id, reviewer_id)
        assertThatThrownBy(() -> reviewAssignmentRepository.saveAndFlush(ReviewAssignment.builder()
                .entry(entry)
                .reviewer(reviewer)
                .status(AssignmentStatus.ASSIGNED)
                .build()))
                .isInstanceOf(DataIntegrityViolationException.class);

        // Score check constraint (1..10): MySQL 8.4 rejects score=11 via chk_jury_review_score
        // (SQL error 3819), which Spring/Hibernate may translate to JpaSystemException rather
        // than DataIntegrityViolationException. Verify rejection and unchanged DB state.
        assertThatThrownBy(() -> juryReviewRepository.saveAndFlush(JuryReview.builder()
                .assignment(assignment)
                .score(11)
                .notes("Invalid")
                .build()))
                .isInstanceOf(DataAccessException.class)
                .hasStackTraceContaining("chk_jury_review_score");
        assertThat(juryReviewRepository.count()).isZero();

        JuryReview review = juryReviewRepository.saveAndFlush(JuryReview.builder()
                .assignment(assignment)
                .score(9)
                .notes("Verified on MySQL 8.4")
                .build());

        Decision decision = decisionRepository.saveAndFlush(Decision.builder()
                .entry(entry)
                .outcome(DecisionOutcome.SELECTED)
                .remarks("Winner")
                .publicationStatus(DecisionPublicationStatus.DRAFT)
                .decidedBy(organizer)
                .build());

        // Unique decision per entry
        assertThatThrownBy(() -> decisionRepository.saveAndFlush(Decision.builder()
                .entry(entry)
                .outcome(DecisionOutcome.DECLINED)
                .remarks("Duplicate")
                .publicationStatus(DecisionPublicationStatus.DRAFT)
                .decidedBy(organizer)
                .build()))
                .isInstanceOf(DataIntegrityViolationException.class);

        // Concurrent publication against real InnoDB SELECT ... FOR UPDATE
        List<String> outcomes = runPairConcurrently(
                () -> attemptPublish(decision.getId()),
                () -> attemptPublish(decision.getId())
        );

        assertThat(outcomes).containsExactlyInAnyOrder("PUBLISHED", "CONFLICT");
        assertThat(notificationRepository.count()).isEqualTo(1);
        assertThat(juryReviewRepository.findById(review.getId()).orElseThrow().isLocked()).isTrue();
    }

    @Test
    void concurrentReviewCreationVsPublishMaintainsLockInvariant() throws Exception {
        ReviewAssignment assignment = reviewAssignmentRepository.saveAndFlush(ReviewAssignment.builder()
                .entry(entry)
                .reviewer(reviewer)
                .status(AssignmentStatus.ASSIGNED)
                .build());

        Decision decision = decisionRepository.saveAndFlush(Decision.builder()
                .entry(entry)
                .outcome(DecisionOutcome.SELECTED)
                .remarks("Ready")
                .publicationStatus(DecisionPublicationStatus.DRAFT)
                .decidedBy(organizer)
                .build());

        List<String> outcomes = runPairConcurrently(
                () -> withUserAuth(reviewer, () -> {
                    try {
                        juryReviewService.create(new JuryReviewCreateRequest(assignment.getId(), 8, "Concurrent create"));
                        return "REVIEW_CREATED";
                    } catch (InvalidStateTransitionException ex) {
                        return "REVIEW_CONFLICT";
                    }
                }),
                () -> attemptPublish(decision.getId())
        );

        assertThat(outcomes).contains("PUBLISHED");
        assertThat(notificationRepository.count()).isEqualTo(1);
        assertThat(decisionRepository.findById(decision.getId()).orElseThrow().getPublicationStatus())
                .isEqualTo(DecisionPublicationStatus.PUBLISHED);

        if (outcomes.contains("REVIEW_CREATED")) {
            List<JuryReview> reviews = juryReviewRepository.findByAssignment_Entry_Id(entry.getId());
            assertThat(reviews).hasSize(1);
            assertThat(reviews.getFirst().isLocked()).isTrue();
        } else {
            assertThat(outcomes).contains("REVIEW_CONFLICT");
            assertThat(juryReviewRepository.findByAssignment_Entry_Id(entry.getId())).isEmpty();
        }
    }

    @Test
    void concurrentReviewUpdateVsPublishMaintainsImmutabilityInvariant() throws Exception {
        ReviewAssignment assignment = reviewAssignmentRepository.saveAndFlush(ReviewAssignment.builder()
                .entry(entry)
                .reviewer(reviewer)
                .status(AssignmentStatus.COMPLETED)
                .build());

        JuryReview review = juryReviewRepository.saveAndFlush(JuryReview.builder()
                .assignment(assignment)
                .score(7)
                .notes("Initial score")
                .locked(false)
                .build());

        Decision decision = decisionRepository.saveAndFlush(Decision.builder()
                .entry(entry)
                .outcome(DecisionOutcome.SELECTED)
                .remarks("Ready")
                .publicationStatus(DecisionPublicationStatus.DRAFT)
                .decidedBy(organizer)
                .build());

        List<String> outcomes = runPairConcurrently(
                () -> withUserAuth(reviewer, () -> {
                    try {
                        juryReviewService.update(review.getId(), new JuryReviewUpdateRequest(10, "Concurrent edit"));
                        return "REVIEW_UPDATED";
                    } catch (InvalidStateTransitionException ex) {
                        return "REVIEW_CONFLICT";
                    }
                }),
                () -> attemptPublish(decision.getId())
        );

        assertThat(outcomes).contains("PUBLISHED");
        JuryReview reloaded = juryReviewRepository.findById(review.getId()).orElseThrow();
        assertThat(reloaded.isLocked()).isTrue();
        if (outcomes.contains("REVIEW_UPDATED")) {
            assertThat(reloaded.getScore()).isEqualTo(10);
            assertThat(reloaded.getNotes()).isEqualTo("Concurrent edit");
        } else {
            assertThat(outcomes).contains("REVIEW_CONFLICT");
            assertThat(reloaded.getScore()).isEqualTo(7);
            assertThat(reloaded.getNotes()).isEqualTo("Initial score");
        }
        assertThat(notificationRepository.count()).isEqualTo(1);
    }

    @Test
    void concurrentDecisionUpdateVsPublishSerializesCleanly() throws Exception {
        Decision decision = decisionRepository.saveAndFlush(Decision.builder()
                .entry(entry)
                .outcome(DecisionOutcome.SELECTED)
                .remarks("Initial outcome")
                .publicationStatus(DecisionPublicationStatus.DRAFT)
                .decidedBy(organizer)
                .build());

        List<String> outcomes = runPairConcurrently(
                () -> withUserAuth(organizer, () -> {
                    try {
                        decisionService.update(decision.getId(),
                                new DecisionUpdateRequest(DecisionOutcome.DECLINED, "Updated before publish"));
                        return "DECISION_UPDATED";
                    } catch (InvalidStateTransitionException ex) {
                        return "UPDATE_CONFLICT";
                    }
                }),
                () -> attemptPublish(decision.getId())
        );

        assertThat(outcomes).contains("PUBLISHED");
        Decision reloaded = decisionRepository.findById(decision.getId()).orElseThrow();
        assertThat(reloaded.getPublicationStatus()).isEqualTo(DecisionPublicationStatus.PUBLISHED);
        if (outcomes.contains("DECISION_UPDATED")) {
            assertThat(reloaded.getOutcome()).isEqualTo(DecisionOutcome.DECLINED);
        } else {
            assertThat(outcomes).contains("UPDATE_CONFLICT");
            assertThat(reloaded.getOutcome()).isEqualTo(DecisionOutcome.SELECTED);
        }
        assertThat(notificationRepository.count()).isEqualTo(1);
    }

    @Test
    void concurrentSubmitVsPatchSerializesCleanly() throws Exception {
        FilmEntry draft = createDraftEntry("Original Title");

        List<String> outcomes = runPairConcurrently(
                () -> attemptSubmit(draft.getId()),
                () -> withUserAuth(filmmaker, () -> {
                    try {
                        filmEntryService.patch(draft.getId(), new FilmEntryPatchRequest(
                                "Patched Title", "Patched synopsis", null, null, null, null, null
                        ));
                        return "PATCH_UPDATED";
                    } catch (InvalidStateTransitionException ex) {
                        return "PATCH_CONFLICT";
                    }
                })
        );

        assertThat(outcomes).contains("SUBMITTED");
        FilmEntry reloaded = filmEntryRepository.findById(draft.getId()).orElseThrow();
        assertThat(reloaded.getStatus()).isEqualTo(EntryStatus.SUBMITTED);
        assertThat(reloaded.getSubmittedAt()).isNotNull();
        if (outcomes.contains("PATCH_UPDATED")) {
            assertThat(reloaded.getTitle()).isEqualTo("Patched Title");
            assertThat(reloaded.getSynopsis()).isEqualTo("Patched synopsis");
        } else {
            assertThat(outcomes).contains("PATCH_CONFLICT");
            assertThat(reloaded.getTitle()).isEqualTo("Original Title");
            assertThat(reloaded.getSynopsis()).isEqualTo("Draft synopsis");
        }

        String titleAfterSubmit = reloaded.getTitle();
        withUserAuth(filmmaker, () -> {
            assertThatThrownBy(() -> filmEntryService.patch(draft.getId(), new FilmEntryPatchRequest(
                    "Post-Submit Patch", null, null, null, null, null, null
            ))).isInstanceOf(InvalidStateTransitionException.class);
            return "OK";
        });
        assertThat(filmEntryRepository.findById(draft.getId()).orElseThrow().getTitle())
                .isEqualTo(titleAfterSubmit);
    }

    @Test
    void concurrentSubmitVsPutSerializesCleanly() throws Exception {
        FilmEntry draft = createDraftEntry("Original Put Title");

        List<String> outcomes = runPairConcurrently(
                () -> attemptSubmit(draft.getId()),
                () -> withUserAuth(filmmaker, () -> {
                    try {
                        filmEntryService.replace(draft.getId(), new FilmEntryReplaceRequest(
                                "Replaced Title",
                                "Replaced synopsis",
                                Set.of("documentary"),
                                null,
                                festival.getId(),
                                "https://vimeo.com/999",
                                null
                        ));
                        return "PUT_UPDATED";
                    } catch (InvalidStateTransitionException ex) {
                        return "PUT_CONFLICT";
                    }
                })
        );

        assertThat(outcomes).contains("SUBMITTED");
        FilmEntry reloaded = filmEntryRepository.findById(draft.getId()).orElseThrow();
        assertThat(reloaded.getStatus()).isEqualTo(EntryStatus.SUBMITTED);
        assertThat(reloaded.getSubmittedAt()).isNotNull();
        if (outcomes.contains("PUT_UPDATED")) {
            assertThat(reloaded.getTitle()).isEqualTo("Replaced Title");
            assertThat(reloaded.getSynopsis()).isEqualTo("Replaced synopsis");
            assertThat(reloaded.getScreeningUrl()).isEqualTo("https://vimeo.com/999");
        } else {
            assertThat(outcomes).contains("PUT_CONFLICT");
            assertThat(reloaded.getTitle()).isEqualTo("Original Put Title");
            assertThat(reloaded.getSynopsis()).isEqualTo("Draft synopsis");
            assertThat(reloaded.getScreeningUrl()).isEqualTo("https://vimeo.com/777");
        }

        String titleAfterSubmit = reloaded.getTitle();
        withUserAuth(filmmaker, () -> {
            assertThatThrownBy(() -> filmEntryService.replace(draft.getId(), new FilmEntryReplaceRequest(
                    "Post-Submit Put",
                    "Should fail",
                    Set.of("documentary"),
                    null,
                    festival.getId(),
                    "https://vimeo.com/111",
                    null
            ))).isInstanceOf(InvalidStateTransitionException.class);
            return "OK";
        });
        assertThat(filmEntryRepository.findById(draft.getId()).orElseThrow().getTitle())
                .isEqualTo(titleAfterSubmit);
    }

    @Test
    void concurrentSubmitVsPosterUploadSerializesCleanly() throws Exception {
        FilmEntry draft = createDraftEntry("Poster Race Film");
        try {
            List<String> outcomes = runPairConcurrently(
                    () -> attemptSubmit(draft.getId()),
                    () -> withUserAuth(filmmaker, () -> {
                        try {
                            filmEntryService.uploadPoster(draft.getId(), validPngFile("race.png"));
                            return "POSTER_UPLOADED";
                        } catch (InvalidStateTransitionException ex) {
                            return "POSTER_CONFLICT";
                        }
                    })
            );

            assertThat(outcomes).contains("SUBMITTED");
            FilmEntry reloaded = filmEntryRepository.findById(draft.getId()).orElseThrow();
            assertThat(reloaded.getStatus()).isEqualTo(EntryStatus.SUBMITTED);
            assertThat(reloaded.getSubmittedAt()).isNotNull();

            long expectedFiles;
            if (outcomes.contains("POSTER_UPLOADED")) {
                expectedFiles = 1;
                assertThat(reloaded.getPosterUrl())
                        .startsWith("/uploads/posters/poster-" + draft.getId() + "-")
                        .endsWith(".png");
            } else {
                expectedFiles = 0;
                assertThat(outcomes).contains("POSTER_CONFLICT");
                assertThat(reloaded.getPosterUrl()).isNull();
            }
            assertThat(countEntryPosterFiles(draft.getId())).isEqualTo(expectedFiles);

            String posterAfterSubmit = reloaded.getPosterUrl();
            withUserAuth(filmmaker, () -> {
                assertThatThrownBy(() -> filmEntryService.uploadPoster(draft.getId(), validPngFile("late.png")))
                        .isInstanceOf(InvalidStateTransitionException.class);
                return "OK";
            });
            assertThat(filmEntryRepository.findById(draft.getId()).orElseThrow().getPosterUrl())
                    .isEqualTo(posterAfterSubmit);
            assertThat(countEntryPosterFiles(draft.getId())).isEqualTo(expectedFiles);

            // Confirm shortlist serializes cleanly and rejects duplicate shortlisting
            withUserAuth(organizer, () -> {
                filmEntryService.shortlist(draft.getId());
                return "SHORTLISTED";
            });
            assertThat(filmEntryRepository.findById(draft.getId()).orElseThrow().getStatus())
                    .isEqualTo(EntryStatus.SHORTLISTED);
            withUserAuth(organizer, () -> {
                assertThatThrownBy(() -> filmEntryService.shortlist(draft.getId()))
                        .isInstanceOf(InvalidStateTransitionException.class);
                return "OK";
            });
        } finally {
            deleteEntryPosterFiles(draft.getId());
        }
    }

    private FilmEntry createDraftEntry(String title) {
        return filmEntryRepository.saveAndFlush(FilmEntry.builder()
                .title(title)
                .synopsis("Draft synopsis")
                .tag(Set.of("documentary"))
                .owner(profile)
                .festival(festival)
                .screeningUrl("https://vimeo.com/777")
                .status(EntryStatus.DRAFT)
                .build());
    }

    private String attemptSubmit(Long entryId) {
        return withUserAuth(filmmaker, () -> {
            try {
                filmEntryService.submit(entryId);
                return "SUBMITTED";
            } catch (InvalidStateTransitionException ex) {
                return "SUBMIT_CONFLICT";
            }
        });
    }

    private MockMultipartFile validPngFile(String filename) {
        byte[] pngHeader = new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00, 0x00, 0x00, 0x0D};
        return new MockMultipartFile("file", filename, "image/png", pngHeader);
    }

    private long countEntryPosterFiles(Long entryId) throws IOException {
        Path dir = Path.of(uploadDir).toAbsolutePath().normalize();
        if (!Files.exists(dir)) {
            return 0;
        }
        String prefix = "poster-" + entryId + "-";
        try (Stream<Path> files = Files.list(dir)) {
            return files.filter(p -> p.getFileName().toString().startsWith(prefix)).count();
        }
    }

    private void deleteEntryPosterFiles(Long entryId) throws IOException {
        Path dir = Path.of(uploadDir).toAbsolutePath().normalize();
        if (!Files.exists(dir)) {
            return;
        }
        String prefix = "poster-" + entryId + "-";
        try (Stream<Path> files = Files.list(dir)) {
            for (Path file : files.filter(p -> p.getFileName().toString().startsWith(prefix)).toList()) {
                Files.deleteIfExists(file);
            }
        }
    }

    private String attemptPublish(Long decisionId) {
        return withUserAuth(organizer, () -> {
            try {
                decisionService.publish(decisionId);
                return "PUBLISHED";
            } catch (InvalidStateTransitionException ex) {
                return "CONFLICT";
            }
        });
    }

    private List<String> runPairConcurrently(
            java.util.concurrent.Callable<String> taskOne,
            java.util.concurrent.Callable<String> taskTwo
    ) throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        try {
            Future<String> f1 = executor.submit(() -> {
                ready.countDown();
                start.await(5, TimeUnit.SECONDS);
                return taskOne.call();
            });
            Future<String> f2 = executor.submit(() -> {
                ready.countDown();
                start.await(5, TimeUnit.SECONDS);
                return taskTwo.call();
            });
            ready.await(5, TimeUnit.SECONDS);
            start.countDown();
            return List.of(f1.get(15, TimeUnit.SECONDS), f2.get(15, TimeUnit.SECONDS));
        } finally {
            executor.shutdownNow();
        }
    }

    private String withUserAuth(User user, java.util.function.Supplier<String> action) {
        UserPrincipal principal = UserPrincipal.fromUser(user);
        UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                principal, null, principal.getAuthorities()
        );
        SecurityContextHolder.getContext().setAuthentication(auth);
        try {
            return action.get();
        } finally {
            SecurityContextHolder.clearContext();
        }
    }
}
