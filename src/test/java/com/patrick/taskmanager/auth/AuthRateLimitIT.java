package com.patrick.taskmanager.auth;

import com.patrick.taskmanager.support.DatabaseCleaner;
import com.patrick.taskmanager.user.UserRole;
import com.patrick.taskmanager.user.UserTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.ObjectMapper;

import static org.hamcrest.Matchers.matchesRegex;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Testcontainers
class AuthRateLimitIT {

    @Container
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16-alpine")
            .withDatabaseName("taskmanager-test")
            .withUsername("test")
            .withPassword("test");

    @Container
    static GenericContainer<?> redis = new GenericContainer<>("redis:7-alpine")
            .withExposedPorts(6379);

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("spring.data.redis.host", redis::getHost);
        registry.add("spring.data.redis.port", () -> redis.getMappedPort(6379));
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
    private RedisConnectionFactory redisConnectionFactory;

    @Value("${app.rate-limit.login.max-attempts-per-user}")
    private int maxAttemptsPerUser;

    @Value("${app.rate-limit.login.max-attempts-per-ip}")
    private int maxAttemptsPerIp;

    @BeforeEach
    void setUp() {
        databaseCleaner.clean();
        try (RedisConnection connection = redisConnectionFactory.getConnection()) {
            connection.serverCommands().flushAll();
        }
        userTestSupport.createUser("rateuser", "correctpassword", UserRole.ROLE_USER);
    }

    private RequestPostProcessor remoteAddr(String ip) {
        return request -> {
            request.setRemoteAddr(ip);
            return request;
        };
    }

    private ResultActions performLogin(String username, String password, String ip) throws Exception {
        AuthRequestDTO request = new AuthRequestDTO(username, password);
        return mockMvc.perform(post("/api/auth/login")
                .with(remoteAddr(ip))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)));
    }

    @Test
    void whenUserMaxAttemptsExceeded_thenReturn429WithRetryAfterHeader() throws Exception {
        String ip = "10.0.0.1";
        for (int i = 0; i < maxAttemptsPerUser; i++) {
            performLogin("rateuser", "wrongpassword", ip)
                    .andExpect(status().isUnauthorized());
        }

        performLogin("rateuser", "wrongpassword", ip)
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"))
                .andExpect(header().string("Retry-After", matchesRegex("^[1-9][0-9]*$")))
                .andExpect(jsonPath("$.status").value(429))
                .andExpect(jsonPath("$.error").value("Too Many Requests"))
                .andExpect(jsonPath("$.message").value("Too many failed login attempts. Please try again later."));
    }

    @Test
    void whenSuccessfulLoginAfterFailuresBelowLimit_thenReturn200() throws Exception {
        String ip = "10.0.0.2";
        performLogin("rateuser", "wrongpassword", ip)
                .andExpect(status().isUnauthorized());
        performLogin("rateuser", "wrongpassword", ip)
                .andExpect(status().isUnauthorized());

        performLogin("rateuser", "correctpassword", ip)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.refreshToken").isNotEmpty());
    }

    @Test
    void whenSuccessfulLoginResetsUserCounter_thenSubsequentFailuresAllowedUpToLimit() throws Exception {
        String ip = "10.0.0.3";
        for (int i = 0; i < maxAttemptsPerUser - 1; i++) {
            performLogin("rateuser", "wrongpassword", ip)
                    .andExpect(status().isUnauthorized());
        }

        performLogin("rateuser", "correctpassword", ip)
                .andExpect(status().isOk());

        for (int i = 0; i < maxAttemptsPerUser - 1; i++) {
            performLogin("rateuser", "wrongpassword", ip)
                    .andExpect(status().isUnauthorized());
        }
    }

    @Test
    void whenUsernameInDifferentCases_thenCounterIsShared() throws Exception {
        String ip = "10.0.0.4";
        for (int i = 0; i < maxAttemptsPerUser - 1; i++) {
            performLogin("RATEUSER", "wrongpassword", ip)
                    .andExpect(status().isUnauthorized());
        }

        performLogin("rateuser", "wrongpassword", ip)
                .andExpect(status().isUnauthorized());

        performLogin("RATEUSER", "wrongpassword", ip)
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"));
    }

    @Test
    void whenIpMaxAttemptsExceededWithDifferentUsers_thenReturn429ForIpWhileOtherIpGets401() throws Exception {
        String limitedIp = "10.0.0.5";
        String otherIp = "10.0.0.6";

        for (int i = 0; i < maxAttemptsPerIp; i++) {
            performLogin("user" + i, "wrongpassword", limitedIp)
                    .andExpect(status().isUnauthorized());
        }

        performLogin("user999", "wrongpassword", limitedIp)
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"))
                .andExpect(jsonPath("$.status").value(429));

        performLogin("user999", "wrongpassword", otherIp)
                .andExpect(status().isUnauthorized());
    }
}
