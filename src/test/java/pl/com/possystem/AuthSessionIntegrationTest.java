package pl.com.possystem;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.transaction.annotation.Transactional;
import pl.com.possystem.domain.AccountStatus;
import pl.com.possystem.domain.UserRole;
import pl.com.possystem.entity.AuthSession;
import pl.com.possystem.entity.User;
import pl.com.possystem.repository.AuthSessionRepository;
import pl.com.possystem.repository.UserRepository;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AuthSessionIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private AuthSessionRepository authSessionRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    @Test
    void refreshRotatesTokenAndLogoutRevokesAccessAndRefreshTokens() throws Exception {
        createActiveUser("session-owner@example.test");
        String login = signIn("session-owner@example.test");
        String firstJwt = JsonPath.read(login, "$.jwt");
        String firstRefresh = JsonPath.read(login, "$.refreshToken");

        assertTrue(JsonPath.<Number>read(login, "$.expiresIn").longValue() > 0);
        assertNotEquals(firstRefresh, "");
        assertTrue(JsonPath.<String>read(login, "$.refreshTokenExpiresAt").length() > 0);
        mockMvc.perform(get("/api/user/profile").header("Authorization", "Bearer " + firstJwt))
                .andExpect(status().isOk());

        String refreshed = mockMvc.perform(post("/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(refreshRequest(firstRefresh)))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        String secondJwt = JsonPath.read(refreshed, "$.jwt");
        String secondRefresh = JsonPath.read(refreshed, "$.refreshToken");
        assertNotEquals(firstRefresh, secondRefresh);

        mockMvc.perform(post("/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(refreshRequest(firstRefresh)))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/user/profile").header("Authorization", "Bearer " + secondJwt))
                .andExpect(status().isOk());

        mockMvc.perform(post("/auth/logout")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(refreshRequest(secondRefresh)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Session logged out"));

        mockMvc.perform(get("/api/user/profile").header("Authorization", "Bearer " + secondJwt))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(refreshRequest(secondRefresh)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void expiredSessionCannotBeRefreshedOrUsedForRequests() throws Exception {
        createActiveUser("expired-session@example.test");
        String login = signIn("expired-session@example.test");
        String jwt = JsonPath.read(login, "$.jwt");
        String refreshToken = JsonPath.read(login, "$.refreshToken");

        AuthSession session = authSessionRepository.findAll().stream()
                .filter(candidate -> candidate.getUser().getEmail().equals("expired-session@example.test"))
                .findFirst()
                .orElseThrow();
        session.setExpiresAt(LocalDateTime.now().minusSeconds(1));
        authSessionRepository.saveAndFlush(session);

        mockMvc.perform(post("/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(refreshRequest(refreshToken)))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/user/profile").header("Authorization", "Bearer " + jwt))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void malformedJsonReturnsBadRequest() throws Exception {
        mockMvc.perform(post("/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Request is malformed or incomplete"));
    }

    @Test
    void missingUserReturnsNotFound() throws Exception {
        createActiveUser("not-found-owner@example.test");
        String login = signIn("not-found-owner@example.test");
        String jwt = JsonPath.read(login, "$.jwt");

        mockMvc.perform(get("/api/user/{id}", 999999L)
                        .header("Authorization", "Bearer " + jwt))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("The requested resource was not found"));
    }

    private User createActiveUser(String email) {
        User user = new User();
        user.setFullName("Test " + email);
        user.setEmail(email);
        user.setPassword(passwordEncoder.encode("session-test-password"));
        user.setRole(UserRole.ROLE_ADMIN);
        user.setStatus(AccountStatus.ACTIVE);
        user.setEmailVerified(true);
        return userRepository.saveAndFlush(user);
    }

    private String signIn(String email) throws Exception {
        return mockMvc.perform(post("/auth/signin")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","password":"session-test-password"}
                                """.formatted(email)))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
    }

    private String refreshRequest(String refreshToken) {
        return """
                {"refreshToken":"%s"}
                """.formatted(refreshToken);
    }
}
