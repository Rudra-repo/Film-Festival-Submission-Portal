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
import edu.sst.filmfestivalsubmissionportal.repository.DecisionRepository;
import edu.sst.filmfestivalsubmissionportal.repository.FestivalRepository;
import edu.sst.filmfestivalsubmissionportal.repository.FilmEntryRepository;
import edu.sst.filmfestivalsubmissionportal.repository.FilmmakerProfileRepository;
import edu.sst.filmfestivalsubmissionportal.repository.JuryReviewRepository;
import edu.sst.filmfestivalsubmissionportal.repository.NotificationRepository;
import edu.sst.filmfestivalsubmissionportal.repository.ReviewAssignmentRepository;
import edu.sst.filmfestivalsubmissionportal.repository.UserRepository;
import edu.sst.filmfestivalsubmissionportal.service.DecisionService;
import edu.sst.filmfestivalsubmissionportal.service.NotificationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;

@SpringBootTest
@ActiveProfiles("test")
class DecisionPublishRollbackTest {

    @Autowired
    private DecisionService decisionService;

    @MockitoSpyBean
    private NotificationService notificationService;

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
    void publishRollsBackDecisionAndReviewLockWhenNotificationCreationFails() {
        FilmmakerProfile profile = filmmakerProfileRepository.save(FilmmakerProfile.builder()
                .name("Rollback Director")
                .email("rollback@example.com")
                .bio("Bio")
                .tag(Set.of("documentary"))
                .build());

        User organizer = userRepository.save(User.builder()
                .email("org-rb@example.com")
                .passwordHash("hashed")
                .role(UserRole.ORGANIZER)
                .enabled(true)
                .build());

        User reviewer = userRepository.save(User.builder()
                .email("rev-rb@example.com")
                .passwordHash("hashed")
                .role(UserRole.REVIEWER)
                .enabled(true)
                .build());

        userRepository.save(User.builder()
                .email("rollback@example.com")
                .passwordHash("hashed")
                .role(UserRole.FILMMAKER)
                .enabled(true)
                .profile(profile)
                .build());

        Festival festival = festivalRepository.save(Festival.builder()
                .name("Rollback Fest")
                .description("Desc")
                .submissionDeadline(Instant.now().plus(7, ChronoUnit.DAYS))
                .startDate(LocalDate.now().plusDays(14))
                .endDate(LocalDate.now().plusDays(20))
                .status(FestivalStatus.OPEN)
                .build());

        FilmEntry entry = filmEntryRepository.save(FilmEntry.builder()
                .title("Atomic Film")
                .synopsis("Syn")
                .tag(Set.of("documentary"))
                .owner(profile)
                .festival(festival)
                .screeningUrl("https://vimeo.com/777")
                .status(EntryStatus.SHORTLISTED)
                .submittedAt(Instant.now())
                .build());

        ReviewAssignment assignment = reviewAssignmentRepository.save(ReviewAssignment.builder()
                .entry(entry)
                .reviewer(reviewer)
                .status(AssignmentStatus.COMPLETED)
                .build());

        JuryReview review = juryReviewRepository.save(JuryReview.builder()
                .assignment(assignment)
                .score(7)
                .notes("Great film")
                .build());

        Decision decision = decisionRepository.save(Decision.builder()
                .entry(entry)
                .outcome(DecisionOutcome.SELECTED)
                .remarks("Top pick")
                .publicationStatus(DecisionPublicationStatus.DRAFT)
                .decidedBy(organizer)
                .build());

        doThrow(new RuntimeException("Simulated notification failure"))
                .when(notificationService)
                .createDecisionPublishedNotification(any(User.class), any(Decision.class));

        assertThatThrownBy(() -> decisionService.publish(decision.getId()))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("Simulated notification failure");

        Decision reloadedDecision = decisionRepository.findById(decision.getId()).orElseThrow();
        JuryReview reloadedReview = juryReviewRepository.findById(review.getId()).orElseThrow();

        assertThat(reloadedDecision.getPublicationStatus()).isEqualTo(DecisionPublicationStatus.DRAFT);
        assertThat(reloadedDecision.getPublishedAt()).isNull();
        assertThat(reloadedReview.isLocked()).isFalse();
        assertThat(reloadedReview.getLockedAt()).isNull();
        assertThat(notificationRepository.count()).isZero();
    }
}
