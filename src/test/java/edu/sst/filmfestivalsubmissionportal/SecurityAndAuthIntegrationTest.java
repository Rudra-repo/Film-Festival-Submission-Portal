package edu.sst.filmfestivalsubmissionportal;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import edu.sst.filmfestivalsubmissionportal.dto.request.FestivalCreateRequest;
import edu.sst.filmfestivalsubmissionportal.dto.request.FilmEntryCreateRequest;
import edu.sst.filmfestivalsubmissionportal.dto.request.FilmEntryPatchRequest;
import edu.sst.filmfestivalsubmissionportal.dto.request.FilmmakerProfilePatchRequest;
import edu.sst.filmfestivalsubmissionportal.dto.request.FilmmakerRegisterRequest;
import edu.sst.filmfestivalsubmissionportal.dto.request.LoginRequest;
import edu.sst.filmfestivalsubmissionportal.entity.Festival;
import edu.sst.filmfestivalsubmissionportal.entity.User;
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
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import javax.crypto.SecretKey;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SecurityAndAuthIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private FilmmakerProfileRepository filmmakerProfileRepository;

    @Autowired
    private FilmEntryRepository filmEntryRepository;

    @Autowired
    private FestivalRepository festivalRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private ReviewAssignmentRepository reviewAssignmentRepository;

    @Autowired
    private JuryReviewRepository juryReviewRepository;

    @Autowired
    private DecisionRepository decisionRepository;

    @Autowired
    private NotificationRepository notificationRepository;

    @Value("${app.security.jwt.secret}")
    private String jwtSecret;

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
    void registerFilmmakerCreatesUserAndProfileWithBcryptHashAndIgnoresInjectedRole() throws Exception {
        String payload = """
                {
                  "name": "Kabir Khan",
                  "email": "kabir@example.com",
                  "password": "StrongPassword123!",
                  "bio": "Short filmmaker",
                  "tags": ["Documentary", "indie"],
                  "role": "ORGANIZER"
                }
                """;

        String body = mockMvc.perform(post("/api/auth/register/filmmaker")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.accessToken").isString())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.user.email").value("kabir@example.com"))
                .andExpect(jsonPath("$.user.role").value("FILMMAKER"))
                .andExpect(jsonPath("$.user.profileId").isNumber())
                .andExpect(jsonPath("$.user.password").doesNotExist())
                .andExpect(jsonPath("$.user.passwordHash").doesNotExist())
                .andReturn()
                .getResponse()
                .getContentAsString();

        User savedUser = userRepository.findByEmailIgnoreCase("kabir@example.com").orElseThrow();
        assertThat(savedUser.getRole()).isEqualTo(UserRole.FILMMAKER);
        assertThat(savedUser.getPasswordHash()).isNotEqualTo("StrongPassword123!");
        assertThat(passwordEncoder.matches("StrongPassword123!", savedUser.getPasswordHash())).isTrue();

        String token = objectMapper.readTree(body).get("accessToken").asText();
        mockMvc.perform(get("/api/auth/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("kabir@example.com"))
                .andExpect(jsonPath("$.role").value("FILMMAKER"));
    }

    @Test
    void duplicateEmailRegistrationReturns409() throws Exception {
        registerFilmmaker("Alice", "alice@example.com", "Password123!");

        FilmmakerRegisterRequest duplicate = new FilmmakerRegisterRequest(
                "Alice Clone", "ALICE@EXAMPLE.COM", "Password456!", "Bio", Set.of("drama")
        );

        mockMvc.perform(post("/api/auth/register/filmmaker")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(duplicate)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    void loginSucceedsWithValidCredentialsAndFailsWithInvalidPassword() throws Exception {
        registerFilmmaker("Alice", "alice@example.com", "Password123!");

        LoginRequest valid = new LoginRequest("alice@example.com", "Password123!");
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(valid)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isString())
                .andExpect(jsonPath("$.user.role").value("FILMMAKER"))
                .andExpect(jsonPath("$.user.passwordHash").doesNotExist());

        LoginRequest wrongPassword = new LoginRequest("alice@example.com", "WrongPass999!");
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(wrongPassword)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void protectedEndpointRejectsMissingInvalidAndExpiredTokens() throws Exception {
        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        // Poster resource handler remains protected (no anonymous access)
        mockMvc.perform(get("/uploads/posters/any-poster.png"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer not.a.valid.jwt"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        registerFilmmaker("Alice", "alice@example.com", "Password123!");
        SecretKey key = Keys.hmacShaKeyFor(Decoders.BASE64.decode(jwtSecret));
        String expiredToken = Jwts.builder()
                .subject("alice@example.com")
                .issuedAt(Date.from(Instant.now().minus(2, ChronoUnit.HOURS)))
                .expiration(Date.from(Instant.now().minus(1, ChronoUnit.HOURS)))
                .signWith(key, Jwts.SIG.HS256)
                .compact();

        mockMvc.perform(get("/api/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + expiredToken))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void filmmakerOwnershipRulesBlockIdorAndSpoofedOwnerId() throws Exception {
        JsonNode alice = registerFilmmaker("Alice", "alice@example.com", "Password123!");
        JsonNode bob = registerFilmmaker("Bob", "bob@example.com", "Password123!");

        String aliceToken = alice.get("accessToken").asText();
        long aliceProfileId = alice.get("user").get("profileId").asLong();
        String bobToken = bob.get("accessToken").asText();
        long bobProfileId = bob.get("user").get("profileId").asLong();

        // Alice can read and patch her own profile
        mockMvc.perform(get("/api/profiles/{id}", aliceProfileId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("alice@example.com"));

        mockMvc.perform(patch("/api/profiles/{id}", aliceProfileId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new FilmmakerProfilePatchRequest(null, null, "Updated bio", null))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bio").value("Updated bio"));

        // Alice cannot read or edit Bob's profile
        mockMvc.perform(get("/api/profiles/{id}", bobProfileId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + aliceToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(patch("/api/profiles/{id}", bobProfileId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new FilmmakerProfilePatchRequest("Hacked", null, null, null))))
                .andExpect(status().isForbidden());

        // Alice tries to spoof Bob's ownerId on film creation -> entry must belong to Alice
        Festival festival = festivalRepository.save(Festival.builder()
                .name("Open Fest")
                .description("Open")
                .submissionDeadline(Instant.now().plus(7, ChronoUnit.DAYS))
                .startDate(LocalDate.now().plusDays(14))
                .endDate(LocalDate.now().plusDays(20))
                .status(FestivalStatus.OPEN)
                .build());

        FilmEntryCreateRequest spoofed = new FilmEntryCreateRequest(
                "Alice Film",
                "Synopsis",
                Set.of("documentary"),
                bobProfileId,
                festival.getId(),
                "https://vimeo.com/123456",
                null
        );

        String entryBody = mockMvc.perform(post("/api/listings")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(spoofed)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.ownerId").value(aliceProfileId))
                .andReturn()
                .getResponse()
                .getContentAsString();

        long aliceEntryId = objectMapper.readTree(entryBody).get("id").asLong();

        // Bob cannot view, edit, or submit Alice's film
        mockMvc.perform(get("/api/listings/{id}", aliceEntryId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bobToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(patch("/api/listings/{id}", aliceEntryId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bobToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new FilmEntryPatchRequest("Tampered", null, null, null))))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/listings/{id}/submit", aliceEntryId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bobToken))
                .andExpect(status().isForbidden());

        // Alice submits her own film, then cannot shortlist it or access organizer submissions
        mockMvc.perform(post("/api/listings/{id}/submit", aliceEntryId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUBMITTED"));

        mockMvc.perform(post("/api/listings/{id}/shortlist", aliceEntryId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + aliceToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/listings/submissions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + aliceToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void organizerCanCreateFestivalAndViewSubmissionsWhileReviewerIsDenied() throws Exception {
        seedAccount("organizer@example.com", "OrgPass123!", UserRole.ORGANIZER);
        seedAccount("reviewer@example.com", "RevPass123!", UserRole.REVIEWER);

        String organizerToken = loginAndGetToken("organizer@example.com", "OrgPass123!");
        String reviewerToken = loginAndGetToken("reviewer@example.com", "RevPass123!");

        FestivalCreateRequest festivalReq = new FestivalCreateRequest(
                "Autumn Indie Fest",
                "Festival for new voices",
                Instant.now().plus(10, ChronoUnit.DAYS),
                LocalDate.now().plusDays(15),
                LocalDate.now().plusDays(20),
                FestivalStatus.OPEN
        );

        // Organizer creates festival and views submissions
        mockMvc.perform(post("/api/festivals")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + organizerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(festivalReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Autumn Indie Fest"));

        mockMvc.perform(get("/api/listings/submissions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + organizerToken))
                .andExpect(status().isOk());

        // Reviewer can access /api/auth/me but is denied organizer and filmmaker endpoints
        mockMvc.perform(get("/api/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + reviewerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("REVIEWER"));

        mockMvc.perform(post("/api/festivals")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + reviewerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(festivalReq)))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/listings/submissions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + reviewerToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/listings")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + reviewerToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/profiles")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + reviewerToken))
                .andExpect(status().isForbidden());
    }

    private JsonNode registerFilmmaker(String name, String email, String password) throws Exception {
        FilmmakerRegisterRequest request = new FilmmakerRegisterRequest(
                name, email, password, "Bio for " + name, Set.of("documentary")
        );
        String body = mockMvc.perform(post("/api/auth/register/filmmaker")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return objectMapper.readTree(body);
    }

    private void seedAccount(String email, String rawPassword, UserRole role) {
        userRepository.save(User.builder()
                .email(email)
                .passwordHash(passwordEncoder.encode(rawPassword))
                .role(role)
                .enabled(true)
                .build());
    }

    private String loginAndGetToken(String email, String password) throws Exception {
        LoginRequest request = new LoginRequest(email, password);
        String body = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return objectMapper.readTree(body).get("accessToken").asText();
    }
}
