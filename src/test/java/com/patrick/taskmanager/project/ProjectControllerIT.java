package com.patrick.taskmanager.project;

import com.patrick.taskmanager.support.DatabaseCleaner;
import com.patrick.taskmanager.user.User;
import com.patrick.taskmanager.user.UserRole;
import com.patrick.taskmanager.user.UserTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.ObjectMapper;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Testcontainers
class ProjectControllerIT {

    @Container
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16-alpine")
            .withDatabaseName("taskmanager-test")
            .withUsername("test")
            .withPassword("test");

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private DatabaseCleaner databaseCleaner;

    @Autowired
    private UserTestSupport userTestSupport;

    @Autowired
    private ProjectTestSupport projectTestSupport;

    @Autowired
    private ProjectRepository projectRepository;

    private User owner;
    private User otherUser;

    @BeforeEach
    void setUp() {
        databaseCleaner.clean();
        owner = userTestSupport.createUser("testuser", "password", UserRole.ROLE_USER);
        otherUser = userTestSupport.createUser("otheruser", "password", UserRole.ROLE_USER);
        userTestSupport.createUser("adminuser", "password", UserRole.ROLE_ADMIN);
    }

    @Test
    @WithMockUser(username = "testuser")
    void createProject_ShouldReturnCreatedProject() throws Exception {
        ProjectRequestDTO request = new ProjectRequestDTO("New Project", "Description", null);

        mockMvc.perform(post("/api/projects")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("New Project"))
                .andExpect(jsonPath("$.archived").value(false))
                .andExpect(jsonPath("$.id").exists());
    }

    @Test
    @WithMockUser(username = "testuser")
    void getProject_WhenOwnProject_thenReturnOk() throws Exception {
        Project project = projectTestSupport.createProject("Own Project", "Own Description", owner);

        mockMvc.perform(get("/api/projects/" + project.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(project.getId()))
                .andExpect(jsonPath("$.name").value("Own Project"))
                .andExpect(jsonPath("$.description").value("Own Description"));
    }

    @Test
    @WithMockUser(username = "otheruser")
    void getProject_WhenOtherUsersProject_thenReturnForbidden() throws Exception {
        Project project = projectTestSupport.createProject("Private Project", "Private Description", owner);

        mockMvc.perform(get("/api/projects/" + project.getId()))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "adminuser", roles = "ADMIN")
    void getProject_WhenAdmin_thenReturnOk() throws Exception {
        Project project = projectTestSupport.createProject("User Project", "User Description", owner);

        mockMvc.perform(get("/api/projects/" + project.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(project.getId()))
                .andExpect(jsonPath("$.name").value("User Project"));
    }

    @Test
    @WithMockUser(username = "testuser")
    void createProject_WhenDuplicateName_thenReturnConflict() throws Exception {
        projectTestSupport.createProject("Duplicate Project", "Existing Description", owner);

        ProjectRequestDTO request = new ProjectRequestDTO("Duplicate Project", "New Description", null);

        mockMvc.perform(post("/api/projects")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict());
    }

    @Test
    @WithMockUser(username = "otheruser")
    void createProject_WhenSameNameAsOtherUsersProject_thenReturnCreated() throws Exception {
        projectTestSupport.createProject("Shared Name", "Description", owner);

        ProjectRequestDTO request = new ProjectRequestDTO("Shared Name", "Mine", null);

        mockMvc.perform(post("/api/projects")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated());
    }

    @Test
    @WithMockUser(username = "testuser")
    void updateProject_WhenOwner_thenReturnUpdatedProjectWithNewVersion() throws Exception {
        Project project = projectTestSupport.createProject("Old name", "Old description", owner);

        ProjectRequestDTO request = new ProjectRequestDTO("New name", "New description", null);

        mockMvc.perform(put("/api/projects/" + project.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("New name"))
                .andExpect(jsonPath("$.description").value("New description"))
                .andExpect(jsonPath("$.version").value(1));
    }

    @Test
    @WithMockUser(username = "testuser")
    void updateProject_WhenKeepingOwnName_thenReturnOk() throws Exception {
        Project project = projectTestSupport.createProject("Same name", "Old description", owner);

        ProjectRequestDTO request = new ProjectRequestDTO("Same name", "New description", null);

        mockMvc.perform(put("/api/projects/" + project.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.description").value("New description"));
    }

    @Test
    @WithMockUser(username = "testuser")
    void updateProject_WhenNameTakenByOwnOtherProject_thenReturnConflict() throws Exception {
        projectTestSupport.createProject("Taken", owner);
        Project project = projectTestSupport.createProject("Other", owner);

        ProjectRequestDTO request = new ProjectRequestDTO("Taken", "Description", null);

        mockMvc.perform(put("/api/projects/" + project.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict());
    }

    @Test
    @WithMockUser(username = "otheruser")
    void updateProject_WhenNotOwner_thenReturnForbidden() throws Exception {
        Project project = projectTestSupport.createProject("Protected", owner);

        ProjectRequestDTO request = new ProjectRequestDTO("Hacked", "Hacked", null);

        mockMvc.perform(put("/api/projects/" + project.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "testuser")
    void archiveProject_WhenOwner_thenReturnArchivedProject() throws Exception {
        Project project = projectTestSupport.createProject("To archive", owner);

        mockMvc.perform(patch("/api/projects/" + project.getId() + "/archived")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ProjectArchiveRequestDTO(true))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.archived").value(true));
    }

    @Test
    @WithMockUser(username = "testuser")
    void archiveProject_WhenArchivedFieldMissing_thenReturnBadRequest() throws Exception {
        Project project = projectTestSupport.createProject("Not archived", owner);

        mockMvc.perform(patch("/api/projects/" + project.getId() + "/archived")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(username = "otheruser")
    void archiveProject_WhenNotOwner_thenReturnForbidden() throws Exception {
        Project project = projectTestSupport.createProject("Not yours", owner);

        mockMvc.perform(patch("/api/projects/" + project.getId() + "/archived")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ProjectArchiveRequestDTO(true))))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "testuser")
    void deleteProject_WhenOwner_thenReturnNoContent() throws Exception {
        Project project = projectTestSupport.createProject("To delete", owner);

        mockMvc.perform(delete("/api/projects/" + project.getId()))
                .andExpect(status().isNoContent());

        assertFalse(projectRepository.existsById(project.getId()));
    }

    @Test
    @WithMockUser(username = "otheruser")
    void deleteProject_WhenNotOwner_thenReturnForbidden() throws Exception {
        Project project = projectTestSupport.createProject("Safe project", owner);

        mockMvc.perform(delete("/api/projects/" + project.getId()))
                .andExpect(status().isForbidden());

        assertTrue(projectRepository.existsById(project.getId()));
    }

    @Test
    @WithMockUser(username = "testuser")
    void getMyProjects_thenReturnOnlyOwnProjects() throws Exception {
        projectTestSupport.createProject("Mine", owner);
        projectTestSupport.createProject("Not mine", otherUser);

        mockMvc.perform(get("/api/projects"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].name").value("Mine"));
    }

    @Test
    @WithMockUser(username = "testuser")
    void createProject_WhenNameBlank_thenReturnBadRequest() throws Exception {
        ProjectRequestDTO request = new ProjectRequestDTO("", "Description", null);

        mockMvc.perform(post("/api/projects")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(username = "testuser")
    void updateProject_WhenNameBlank_thenReturnBadRequest() throws Exception {
        Project project = projectTestSupport.createProject("Valid name", owner);

        ProjectRequestDTO request = new ProjectRequestDTO("", "Description", null);

        mockMvc.perform(put("/api/projects/" + project.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(username = "testuser")
    void getProject_WhenNotFound_thenReturnNotFound() throws Exception {
        mockMvc.perform(get("/api/projects/999999"))
                .andExpect(status().isNotFound());
    }

    @Test
    void getProject_WhenNotLoggedIn_thenReturnUnauthorized() throws Exception {
        mockMvc.perform(get("/api/projects/1"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void saveProject_WhenStaleVersion_thenThrowOptimisticLockingFailure() {
        Project created = projectTestSupport.createProject("Contended", owner);

        // two separate reads = two detached copies with the same version
        Project copyA = projectRepository.findById(created.getId()).orElseThrow();
        Project copyB = projectRepository.findById(created.getId()).orElseThrow();

        copyA.setName("Edited by A");
        projectRepository.saveAndFlush(copyA);   // succeeds, version 0 -> 1

        copyB.setName("Edited by B");
        assertThrows(ObjectOptimisticLockingFailureException.class,
                () -> projectRepository.saveAndFlush(copyB));   // still holds version 0
    }
}
