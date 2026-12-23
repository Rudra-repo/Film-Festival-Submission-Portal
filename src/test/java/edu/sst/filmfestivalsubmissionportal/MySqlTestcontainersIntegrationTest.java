package edu.sst.filmfestivalsubmissionportal;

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
import edu.sst.filmfestivalsubmissionportal.service.DecisionService;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.dao.DataIntegrityViolationException;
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
 * and concurrent row-locked decision publication. Automatically skipped when Docker
 * is unavailable in the local environment.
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
    void flywayV1ToV6AppliedAndConstraintsEnforcedOnMySql() {
        assertThat(flyway.info().applied()).hasSize(6);

        FilmmakerProfile profile = filmmakerProfileRepository.save(FilmmakerProfile.builder()
                .name("MySQL Director")
                .email("mysql-dir@example.com")
                .bio("Bio")
                .tag(Set.of("documentary"))
                .build());

        User organizer = userRepository.save(User.builder()
                .email("mysql-org@example.com")
                .passwordHash("hashed")
                .role(UserRole.ORGANIZER)
                .enabled(true)
                .build());

        User reviewer = userRepository.save(User.builder()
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

        FilmEntry entry = filmEntryRepository.save(FilmEntry.builder()
                .title("InnoDB Chronicle")
                .synopsis("Syn")
                .tag(Set.of("documentary"))
                .owner(profile)
                .festival(festival)
                .screeningUrl("https://vimeo.com/888")
                .status(EntryStatus.SHORTLISTED)
                .submittedAt(Instant.now())
                .build());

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

        // Score check constraint (1..10)
        assertThatThrownBy(() -> juryReviewRepository.saveAndFlush(JuryReview.builder()
                .assignment(assignment)
                .score(11)
                .notes("Invalid")
                .build()))
                .isInstanceOf(DataIntegrityViolationException.class);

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
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        try {
            Future<String> f1 = executor.submit(() -> runPublish(decision.getId(), ready, start));
            Future<String> f2 = executor.submit(() -> runPublish(decision.getId(), ready, start));
            ready.await(5, TimeUnit.SECONDS);
            start.countDown();
            List<String> outcomes = List.of(f1.get(15, TimeUnit.SECONDS), f2.get(15, TimeUnit.SECONDS));
            assertThat(outcomes).containsExactlyInAnyOrder("PUBLISHED", "CONFLICT");
        } catch (Exception ex) {
            throw new RuntimeException(ex);
        } finally {
            executor.shutdownNow();
        }

        assertThat(notificationRepository.count()).isEqualTo(1);
        assertThat(juryReviewRepository.findById(review.getId()).orElseThrow().isLocked()).isTrue();
    }

    private String runPublish(Long decisionId, CountDownLatch ready, CountDownLatch start) throws InterruptedException {
        ready.countDown();
        start.await(5, TimeUnit.SECONDS);
        try {
            decisionService.publish(decisionId);
            return "PUBLISHED";
        } catch (InvalidStateTransitionException ex) {
            return "CONFLICT";
        }
    }
}
