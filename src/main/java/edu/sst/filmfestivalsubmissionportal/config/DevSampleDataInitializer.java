package edu.sst.filmfestivalsubmissionportal.config;

import edu.sst.filmfestivalsubmissionportal.entity.Decision;
import edu.sst.filmfestivalsubmissionportal.entity.Festival;
import edu.sst.filmfestivalsubmissionportal.entity.FilmEntry;
import edu.sst.filmfestivalsubmissionportal.entity.FilmmakerProfile;
import edu.sst.filmfestivalsubmissionportal.entity.JuryReview;
import edu.sst.filmfestivalsubmissionportal.entity.Notification;
import edu.sst.filmfestivalsubmissionportal.entity.ReviewAssignment;
import edu.sst.filmfestivalsubmissionportal.entity.User;
import edu.sst.filmfestivalsubmissionportal.enums.AssignmentStatus;
import edu.sst.filmfestivalsubmissionportal.enums.DecisionOutcome;
import edu.sst.filmfestivalsubmissionportal.enums.DecisionPublicationStatus;
import edu.sst.filmfestivalsubmissionportal.enums.EntryStatus;
import edu.sst.filmfestivalsubmissionportal.enums.FestivalStatus;
import edu.sst.filmfestivalsubmissionportal.enums.NotificationType;
import edu.sst.filmfestivalsubmissionportal.enums.UserRole;
import edu.sst.filmfestivalsubmissionportal.repository.DecisionRepository;
import edu.sst.filmfestivalsubmissionportal.repository.FestivalRepository;
import edu.sst.filmfestivalsubmissionportal.repository.FilmEntryRepository;
import edu.sst.filmfestivalsubmissionportal.repository.FilmmakerProfileRepository;
import edu.sst.filmfestivalsubmissionportal.repository.JuryReviewRepository;
import edu.sst.filmfestivalsubmissionportal.repository.NotificationRepository;
import edu.sst.filmfestivalsubmissionportal.repository.ReviewAssignmentRepository;
import edu.sst.filmfestivalsubmissionportal.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Set;

/**
 * Seeds realistic sample data strictly in the {@code dev} profile when
 * {@code app.seed.enabled=true} ({@code APP_SEED_ENABLED=true}) and
 * {@code SEED_DEFAULT_PASSWORD} is provided. Never overwrites existing data.
 */
@Component
@Profile("dev")
@ConditionalOnProperty(name = "app.seed.enabled", havingValue = "true")
@RequiredArgsConstructor
@Slf4j
public class DevSampleDataInitializer implements ApplicationRunner {

    private final UserRepository userRepository;
    private final FilmmakerProfileRepository filmmakerProfileRepository;
    private final FestivalRepository festivalRepository;
    private final FilmEntryRepository filmEntryRepository;
    private final ReviewAssignmentRepository reviewAssignmentRepository;
    private final JuryReviewRepository juryReviewRepository;
    private final DecisionRepository decisionRepository;
    private final NotificationRepository notificationRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.seed.default-password:}")
    private String seedPassword;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (userRepository.count() > 0 || festivalRepository.count() > 0) {
            log.info("Skipping dev sample seed data because database already contains records.");
            return;
        }
        if (seedPassword == null || seedPassword.isBlank() || seedPassword.length() < 8) {
            throw new IllegalStateException(
                    "APP_SEED_ENABLED=true requires SEED_DEFAULT_PASSWORD (at least 8 characters) to be set"
            );
        }

        String hash = passwordEncoder.encode(seedPassword);
        Instant now = Instant.now();

        User organizer = userRepository.save(User.builder()
                .email("organizer@festival.local")
                .passwordHash(hash)
                .role(UserRole.ORGANIZER)
                .enabled(true)
                .build());

        User reviewerOne = userRepository.save(User.builder()
                .email("maya@jury.local")
                .passwordHash(hash)
                .role(UserRole.REVIEWER)
                .enabled(true)
                .build());

        User reviewerTwo = userRepository.save(User.builder()
                .email("arjun@jury.local")
                .passwordHash(hash)
                .role(UserRole.REVIEWER)
                .enabled(true)
                .build());

        FilmmakerProfile profileAnanya = filmmakerProfileRepository.save(FilmmakerProfile.builder()
                .name("Ananya Rao")
                .email("ananya@filmmaker.local")
                .bio("Independent documentary filmmaker based in Bengaluru.")
                .tag(Set.of("Documentary", "indie"))
                .build());

        FilmmakerProfile profileRohan = filmmakerProfileRepository.save(FilmmakerProfile.builder()
                .name("Rohan Kulkarni")
                .email("rohan@filmmaker.local")
                .bio("Short fiction director exploring urban stories.")
                .tag(Set.of("short-film", "fiction"))
                .build());

        User ananyaUser = userRepository.save(User.builder()
                .email("ananya@filmmaker.local")
                .passwordHash(hash)
                .role(UserRole.FILMMAKER)
                .enabled(true)
                .profile(profileAnanya)
                .build());

        userRepository.save(User.builder()
                .email("rohan@filmmaker.local")
                .passwordHash(hash)
                .role(UserRole.FILMMAKER)
                .enabled(true)
                .profile(profileRohan)
                .build());

        Festival monsoonFest = festivalRepository.save(Festival.builder()
                .name("Monsoon International Film Festival")
                .description("Annual showcase for independent documentaries and short films.")
                .submissionDeadline(now.plus(30, ChronoUnit.DAYS))
                .startDate(LocalDate.now().plusDays(45))
                .endDate(LocalDate.now().plusDays(52))
                .status(FestivalStatus.OPEN)
                .build());

        FilmEntry shortlistedDoc = filmEntryRepository.save(FilmEntry.builder()
                .title("Echoes of Monsoon")
                .synopsis("An intimate documentary following coastal fishermen during the monsoon.")
                .tag(Set.of("Documentary", "feature"))
                .owner(profileAnanya)
                .festival(monsoonFest)
                .screeningUrl("https://vimeo.com/100000001")
                .status(EntryStatus.SHORTLISTED)
                .submittedAt(now.minus(3, ChronoUnit.DAYS))
                .build());

        FilmEntry submittedShort = filmEntryRepository.save(FilmEntry.builder()
                .title("Midnight Local")
                .synopsis("Two strangers cross paths on the last commuter train.")
                .tag(Set.of("short-film", "fiction"))
                .owner(profileRohan)
                .festival(monsoonFest)
                .screeningUrl("https://vimeo.com/100000002")
                .status(EntryStatus.SUBMITTED)
                .submittedAt(now.minus(2, ChronoUnit.DAYS))
                .build());

        filmEntryRepository.save(FilmEntry.builder()
                .title("Paper Lanterns")
                .synopsis("Unfinished draft awaiting final screening link.")
                .tag(Set.of("short-film", "indie"))
                .owner(profileAnanya)
                .festival(monsoonFest)
                .status(EntryStatus.DRAFT)
                .build());

        ReviewAssignment assignmentOne = reviewAssignmentRepository.save(ReviewAssignment.builder()
                .entry(shortlistedDoc)
                .reviewer(reviewerOne)
                .status(AssignmentStatus.COMPLETED)
                .build());

        ReviewAssignment assignmentTwo = reviewAssignmentRepository.save(ReviewAssignment.builder()
                .entry(submittedShort)
                .reviewer(reviewerTwo)
                .status(AssignmentStatus.COMPLETED)
                .build());

        juryReviewRepository.save(JuryReview.builder()
                .assignment(assignmentOne)
                .score(9)
                .notes("Remarkable sound design and compassionate storytelling.")
                .locked(true)
                .lockedAt(now.minus(1, ChronoUnit.DAYS))
                .build());

        juryReviewRepository.save(JuryReview.builder()
                .assignment(assignmentTwo)
                .score(6)
                .notes("Solid performances; pacing slows in the second act.")
                .locked(false)
                .build());

        Decision publishedDecision = decisionRepository.save(Decision.builder()
                .entry(shortlistedDoc)
                .outcome(DecisionOutcome.SELECTED)
                .remarks("Selected for the official documentary competition.")
                .publicationStatus(DecisionPublicationStatus.PUBLISHED)
                .decidedBy(organizer)
                .publishedAt(now.minus(1, ChronoUnit.DAYS))
                .build());

        decisionRepository.save(Decision.builder()
                .entry(submittedShort)
                .outcome(DecisionOutcome.DECLINED)
                .remarks("Draft internal decision — not yet published.")
                .publicationStatus(DecisionPublicationStatus.DRAFT)
                .decidedBy(organizer)
                .build());

        notificationRepository.save(Notification.builder()
                .recipient(ananyaUser)
                .decision(publishedDecision)
                .type(NotificationType.DECISION_PUBLISHED)
                .title("Film Selected: Echoes of Monsoon")
                .message("Congratulations! Your film \"Echoes of Monsoon\" has been selected.")
                .read(false)
                .build());

        log.info("Seeded dev sample data: 1 organizer, 2 reviewers, 2 filmmakers, 1 festival, 3 entries, 2 reviews, 2 decisions, 1 notification.");
    }
}
