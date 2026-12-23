package edu.sst.filmfestivalsubmissionportal;

import com.fasterxml.jackson.databind.ObjectMapper;
import edu.sst.filmfestivalsubmissionportal.dto.request.FilmmakerProfileCreateRequest;
import edu.sst.filmfestivalsubmissionportal.dto.request.FilmmakerProfilePatchRequest;
import edu.sst.filmfestivalsubmissionportal.dto.request.FilmmakerProfileReplaceRequest;
import edu.sst.filmfestivalsubmissionportal.entity.FilmmakerProfile;
import edu.sst.filmfestivalsubmissionportal.repository.DecisionRepository;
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
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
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
@WithMockUser(roles = "ORGANIZER")
class FilmmakerProfileIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private FilmmakerProfileRepository filmmakerProfileRepository;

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

    @BeforeEach
    void setUp() {
        notificationRepository.deleteAll();
        decisionRepository.deleteAll();
        juryReviewRepository.deleteAll();
        reviewAssignmentRepository.deleteAll();
        userRepository.deleteAll();
        filmEntryRepository.deleteAll();
        filmmakerProfileRepository.deleteAll();
        notificationRepository.flush();
        decisionRepository.flush();
        juryReviewRepository.flush();
        reviewAssignmentRepository.flush();
        userRepository.flush();
        filmEntryRepository.flush();
        filmmakerProfileRepository.flush();
    }

    @Test
    void createAndRetrieveAndListProfiles() throws Exception {
        FilmmakerProfileCreateRequest request = new FilmmakerProfileCreateRequest(
                "Ananya Rao",
                "ananya@example.com",
                "Independent documentary filmmaker",
                Set.of("Documentary", "indie", "DOCUMENTARY")
        );

        String responseBody = mockMvc.perform(post("/api/profiles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.name").value("Ananya Rao"))
                .andExpect(jsonPath("$.email").value("ananya@example.com"))
                .andExpect(jsonPath("$.bio").value("Independent documentary filmmaker"))
                .andExpect(jsonPath("$.tag", hasSize(2)))
                .andReturn()
                .getResponse()
                .getContentAsString();

        Long createdId = objectMapper.readTree(responseBody).get("id").asLong();

        mockMvc.perform(get("/api/profiles/{id}", createdId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(createdId))
                .andExpect(jsonPath("$.name").value("Ananya Rao"));

        mockMvc.perform(get("/api/profiles"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(createdId));
    }

    @Test
    void createRejectsDuplicateEmailCaseInsensitively() throws Exception {
        saveProfile("Ananya Rao", "ananya@example.com", "Bio", Set.of("documentary"));

        FilmmakerProfileCreateRequest duplicate = new FilmmakerProfileCreateRequest(
                "Another Filmmaker",
                "ANANYA@EXAMPLE.COM",
                "Other bio",
                Set.of("drama")
        );

        mockMvc.perform(post("/api/profiles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(duplicate)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("Conflict"));
    }

    @Test
    void createRejectsInvalidInput() throws Exception {
        FilmmakerProfileCreateRequest invalid = new FilmmakerProfileCreateRequest(
                "   ",
                "not-an-email",
                "Bio",
                Set.of("documentary")
        );

        mockMvc.perform(post("/api/profiles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.validationErrors.name").exists())
                .andExpect(jsonPath("$.validationErrors.email").exists());
    }

    @Test
    void findByIdReturns404WhenMissing() throws Exception {
        mockMvc.perform(get("/api/profiles/{id}", 99999L))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.path").value("/api/profiles/99999"));
    }

    @Test
    void replaceUpdatesFullEditableStateAndAllowsSameEmailCaseChange() throws Exception {
        FilmmakerProfile existing = saveProfile("Old Name", "director@example.com", "Old bio", Set.of("old"));
        saveProfile("Second", "second@example.com", "Second bio", Set.of("drama"));

        FilmmakerProfileReplaceRequest replaceRequest = new FilmmakerProfileReplaceRequest(
                "New Name",
                "Director@Example.com",
                null,
                null
        );

        mockMvc.perform(put("/api/profiles/{id}", existing.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(replaceRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(existing.getId()))
                .andExpect(jsonPath("$.name").value("New Name"))
                .andExpect(jsonPath("$.email").value("Director@Example.com"))
                .andExpect(jsonPath("$.bio").value(nullValue()))
                .andExpect(jsonPath("$.tag", hasSize(0)));

        FilmmakerProfileReplaceRequest conflicting = new FilmmakerProfileReplaceRequest(
                "New Name",
                "second@example.com",
                "Bio",
                Set.of("drama")
        );

        mockMvc.perform(put("/api/profiles/{id}", existing.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(conflicting)))
                .andExpect(status().isConflict());
    }

    @Test
    void patchPreservesOmittedFieldsAndClearsOptionalFieldsAndRejectsBlankRequired() throws Exception {
        FilmmakerProfile existing = saveProfile("Mira", "mira@example.com", "Initial bio", Set.of("documentary", "indie"));

        // Omitted/null fields remain unchanged
        FilmmakerProfilePatchRequest partial = new FilmmakerProfilePatchRequest("Mira Nair", null, null, null);
        mockMvc.perform(patch("/api/profiles/{id}", existing.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(partial)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Mira Nair"))
                .andExpect(jsonPath("$.email").value("mira@example.com"))
                .andExpect(jsonPath("$.bio").value("Initial bio"))
                .andExpect(jsonPath("$.tag", containsInAnyOrder("documentary", "indie")));

        // Empty string clears bio; empty collection clears tags
        FilmmakerProfilePatchRequest clearOptional = new FilmmakerProfilePatchRequest(null, null, "", Set.of());
        mockMvc.perform(patch("/api/profiles/{id}", existing.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(clearOptional)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Mira Nair"))
                .andExpect(jsonPath("$.bio").value(""))
                .andExpect(jsonPath("$.tag", hasSize(0)));

        // Blank required field is rejected
        mockMvc.perform(patch("/api/profiles/{id}", existing.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"   \"}"))
                .andExpect(status().isBadRequest());

        // Blank email is rejected
        mockMvc.perform(patch("/api/profiles/{id}", existing.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\": \"\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void searchByTagIsCaseInsensitiveExactAndDistinct() throws Exception {
        saveProfile("A", "a@example.com", "Bio A", Set.of("Documentary", "short-film"));
        saveProfile("B", "b@example.com", "Bio B", Set.of("documentary"));
        saveProfile("C", "c@example.com", "Bio C", Set.of("docudrama"));

        mockMvc.perform(get("/api/profiles/search").param("tag", "DOCUMENTARY"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[*].name", containsInAnyOrder("A", "B")));

        // Partial substring must not match
        mockMvc.perform(get("/api/profiles/search").param("tag", "doc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        // No matches returns empty list
        mockMvc.perform(get("/api/profiles/search").param("tag", "animation"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        // Blank tag returns empty list
        mockMvc.perform(get("/api/profiles/search").param("tag", "   "))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    @Transactional
    void repositoryMethodsWorkDirectly() {
        filmmakerProfileRepository.save(FilmmakerProfile.builder()
                .name("Direct")
                .email("Direct@Example.com")
                .bio("Bio")
                .tag(Set.of("Documentary", "Feature"))
                .build());

        assertThat(filmmakerProfileRepository.findByEmailIgnoreCase("direct@example.com")).isPresent();
        List<FilmmakerProfile> matched = filmmakerProfileRepository.findDistinctByTag("documentary");
        assertThat(matched).hasSize(1);
        assertThat(matched.getFirst().getName()).isEqualTo("Direct");
    }

    private FilmmakerProfile saveProfile(String name, String email, String bio, Set<String> tags) {
        return filmmakerProfileRepository.save(FilmmakerProfile.builder()
                .name(name)
                .email(email)
                .bio(bio)
                .tag(tags)
                .build());
    }
}
