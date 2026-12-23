package edu.sst.filmfestivalsubmissionportal;

import com.fasterxml.jackson.databind.ObjectMapper;
import edu.sst.filmfestivalsubmissionportal.dto.request.FilmEntryCreateRequest;
import edu.sst.filmfestivalsubmissionportal.dto.request.FilmEntryPatchRequest;
import edu.sst.filmfestivalsubmissionportal.dto.request.FilmEntryReplaceRequest;
import edu.sst.filmfestivalsubmissionportal.entity.FilmEntry;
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
class FilmEntryIntegrationTest {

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

    private FilmmakerProfile ownerOne;
    private FilmmakerProfile ownerTwo;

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

        ownerOne = filmmakerProfileRepository.save(FilmmakerProfile.builder()
                .name("Owner One")
                .email("owner1@example.com")
                .bio("Bio 1")
                .tag(Set.of("documentary"))
                .build());

        ownerTwo = filmmakerProfileRepository.save(FilmmakerProfile.builder()
                .name("Owner Two")
                .email("owner2@example.com")
                .bio("Bio 2")
                .tag(Set.of("fiction"))
                .build());
    }

    @Test
    void createRetrieveAndListEntries() throws Exception {
        FilmEntryCreateRequest request = new FilmEntryCreateRequest(
                "Echoes of Monsoon",
                "A portrait of coastal fishermen",
                Set.of("short-film", "documentary", "Short-Film"),
                ownerOne.getId()
        );

        String responseBody = mockMvc.perform(post("/api/listings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.title").value("Echoes of Monsoon"))
                .andExpect(jsonPath("$.synopsis").value("A portrait of coastal fishermen"))
                .andExpect(jsonPath("$.ownerId").value(ownerOne.getId()))
                .andExpect(jsonPath("$.ownerName").value("Owner One"))
                .andExpect(jsonPath("$.createdAt").exists())
                .andExpect(jsonPath("$.tag", hasSize(2)))
                .andReturn()
                .getResponse()
                .getContentAsString();

        Long createdId = objectMapper.readTree(responseBody).get("id").asLong();

        mockMvc.perform(get("/api/listings/{id}", createdId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(createdId))
                .andExpect(jsonPath("$.title").value("Echoes of Monsoon"));

        mockMvc.perform(get("/api/listings"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));
    }

    @Test
    void createFailsWith404ForMissingOwnerAnd400ForInvalidPayload() throws Exception {
        FilmEntryCreateRequest missingOwner = new FilmEntryCreateRequest(
                "Lost Signal",
                "Synopsis",
                Set.of("short-film"),
                99999L
        );

        mockMvc.perform(post("/api/listings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(missingOwner)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));

        FilmEntryCreateRequest blankTitle = new FilmEntryCreateRequest("", "Synopsis", Set.of("drama"), ownerOne.getId());

        mockMvc.perform(post("/api/listings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(blankTitle)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.title").exists());

        FilmEntryCreateRequest missingOwnerId = new FilmEntryCreateRequest("Valid Title", "Synopsis", Set.of("drama"), null);

        mockMvc.perform(post("/api/listings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(missingOwnerId)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("ownerId is required"));
    }

    @Test
    void replaceUpdatesEditableStateAndPreservesOwnerWhenOmitted() throws Exception {
        FilmEntry existing = saveEntry("Old Title", "Old synopsis", Set.of("old"), ownerOne);

        FilmEntryReplaceRequest replaceWithoutOwner = new FilmEntryReplaceRequest(
                "New Title",
                null,
                null,
                null
        );

        mockMvc.perform(put("/api/listings/{id}", existing.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(replaceWithoutOwner)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("New Title"))
                .andExpect(jsonPath("$.synopsis").value(nullValue()))
                .andExpect(jsonPath("$.tag", hasSize(0)))
                .andExpect(jsonPath("$.ownerId").value(ownerOne.getId()));

        FilmEntryReplaceRequest replaceWithMissingOwner = new FilmEntryReplaceRequest(
                "New Title",
                "Updated synopsis",
                Set.of("drama"),
                99999L
        );

        mockMvc.perform(put("/api/listings/{id}", existing.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(replaceWithMissingOwner)))
                .andExpect(status().isNotFound());
    }

    @Test
    void patchPreservesUnspecifiedFieldsAndClearsOptionalFields() throws Exception {
        FilmEntry existing = saveEntry("Dawn", "Original synopsis", Set.of("short-film", "indie"), ownerOne);

        // Update only title
        FilmEntryPatchRequest titleOnly = new FilmEntryPatchRequest("Dawn Revisited", null, null, null);
        mockMvc.perform(patch("/api/listings/{id}", existing.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(titleOnly)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Dawn Revisited"))
                .andExpect(jsonPath("$.synopsis").value("Original synopsis"))
                .andExpect(jsonPath("$.tag", containsInAnyOrder("short-film", "indie")))
                .andExpect(jsonPath("$.ownerId").value(ownerOne.getId()));

        // Clear synopsis and tags, reassign owner
        FilmEntryPatchRequest clearAndReassign = new FilmEntryPatchRequest(null, "", Set.of(), ownerTwo.getId());
        mockMvc.perform(patch("/api/listings/{id}", existing.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(clearAndReassign)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Dawn Revisited"))
                .andExpect(jsonPath("$.synopsis").value(""))
                .andExpect(jsonPath("$.tag", hasSize(0)))
                .andExpect(jsonPath("$.ownerId").value(ownerTwo.getId()))
                .andExpect(jsonPath("$.ownerName").value("Owner Two"));

        // Blank title rejected
        mockMvc.perform(patch("/api/listings/{id}", existing.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\": \"  \"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void searchByTagIsCaseInsensitiveExactAndDistinct() throws Exception {
        saveEntry("Film A", "Syn A", Set.of("Short-Film", "drama"), ownerOne);
        saveEntry("Film B", "Syn B", Set.of("short-film"), ownerTwo);
        saveEntry("Film C", "Syn C", Set.of("short"), ownerOne);

        mockMvc.perform(get("/api/listings/search").param("tag", "SHORT-FILM"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[*].title", containsInAnyOrder("Film A", "Film B")));

        mockMvc.perform(get("/api/listings/search").param("tag", "short"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].title").value("Film C"));

        mockMvc.perform(get("/api/listings/search").param("tag", "sci-fi"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void findByOwnerIdChecksOwnerExistenceAndReturnsEntries() throws Exception {
        saveEntry("Film A", "Syn A", Set.of("short-film"), ownerOne);
        saveEntry("Film B", "Syn B", Set.of("drama"), ownerOne);

        mockMvc.perform(get("/api/listings/by-owner/{ownerId}", ownerOne.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[*].title", containsInAnyOrder("Film A", "Film B")));

        // Existing owner with no entries returns empty list (200)
        mockMvc.perform(get("/api/listings/by-owner/{ownerId}", ownerTwo.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        // Missing owner returns 404
        mockMvc.perform(get("/api/listings/by-owner/{ownerId}", 99999L))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    @Transactional
    void repositoryMethodsWorkDirectly() {
        saveEntry("Direct Film", "Syn", Set.of("Short-Film", "Indie"), ownerOne);

        List<FilmEntry> byOwner = filmEntryRepository.findByOwner_Id(ownerOne.getId());
        assertThat(byOwner).hasSize(1);
        assertThat(byOwner.getFirst().getTitle()).isEqualTo("Direct Film");

        List<FilmEntry> byTag = filmEntryRepository.findDistinctByTag("short-film");
        assertThat(byTag).hasSize(1);
        assertThat(byTag.getFirst().getTitle()).isEqualTo("Direct Film");
    }

    private FilmEntry saveEntry(String title, String synopsis, Set<String> tags, FilmmakerProfile owner) {
        return filmEntryRepository.save(FilmEntry.builder()
                .title(title)
                .synopsis(synopsis)
                .tag(tags)
                .owner(owner)
                .build());
    }
}
