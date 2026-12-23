package edu.sst.filmfestivalsubmissionportal;

import edu.sst.filmfestivalsubmissionportal.dto.request.DecisionUpdateRequest;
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
import edu.sst.filmfestivalsubmissionportal.service.JuryReviewService;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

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
    private JuryReviewService juryReviewService;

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

        FilmmakerProfile profile = filmmakerProfileRepository.save(FilmmakerProfile.builder()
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

        userRepository.save(User.builder()
                .email("mysql-dir@example.com")
                .passwordHash("hashed")
                .role(UserRole.FILMMAKER)
                .enabled(true)
                .profile(profile)
                .build());

        Festival festival = festivalRepository.save(Festival.builder()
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
