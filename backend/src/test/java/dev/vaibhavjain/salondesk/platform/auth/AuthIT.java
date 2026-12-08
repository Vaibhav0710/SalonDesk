package dev.vaibhavjain.salondesk.platform.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.ResultActions;

import dev.vaibhavjain.salondesk.platform.testsupport.PostgresIT;
import jakarta.servlet.http.Cookie;

class AuthIT extends PostgresIT {

    private static final String ADMIN_EMAIL = "admin@salondesk.test";
    private static final String ADMIN_PASSWORD = "test-admin-password";
    private static final String OWNER_PASSWORD = "owner-password-1";

    @Autowired
    private AdminBootstrap adminBootstrap;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @BeforeEach
    void setUp() {
        truncateAll();
        adminBootstrap.createAdminIfMissing();
    }

    @Test
    void adminIsCreatedOnFirstStartWithPasswordChangeRequired() {
        adminBootstrap.createAdminIfMissing(); // a second start must not create a second admin

        Map<String, Object> admin = jdbc.queryForMap("SELECT * FROM app_user");
        assertThat(admin.get("email")).isEqualTo(ADMIN_EMAIL);
        assertThat(admin.get("platform_admin")).isEqualTo(true);
        assertThat(admin.get("must_change_password")).isEqualTo(true);
        assertThat((String) admin.get("password_hash")).startsWith("{bcrypt}").doesNotContain(ADMIN_PASSWORD);
    }

    @Test
    void loginWithCorrectPasswordReturnsMe() throws Exception {
        // The session cookie's flags are checked over real HTTP in LoginFlowIT.
        login(ADMIN_EMAIL, ADMIN_PASSWORD)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(ADMIN_EMAIL))
                .andExpect(jsonPath("$.platformAdmin").value(true))
                .andExpect(jsonPath("$.mustChangePassword").value(true));
    }

    @Test
    void loginIsCaseInsensitiveOnEmail() throws Exception {
        login("Admin@SalonDesk.TEST", ADMIN_PASSWORD).andExpect(status().isOk());
    }

    @Test
    void wrongPasswordReturns401InvalidCredentials() throws Exception {
        login(ADMIN_EMAIL, "wrong-password")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
    }

    @Test
    void unknownEmailGetsTheSameAnswerAsWrongPassword() throws Exception {
        login("nobody@salondesk.test", "wrong-password")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
    }

    @Test
    void disabledUserCannotLogIn() throws Exception {
        jdbc.update("UPDATE app_user SET enabled = false");

        login(ADMIN_EMAIL, ADMIN_PASSWORD).andExpect(status().isUnauthorized());
    }

    @Test
    void sixthFailedLoginWithin15MinutesReturns429() throws Exception {
        for (int i = 0; i < 5; i++) {
            login("ratelimit@salondesk.test", "wrong-password").andExpect(status().isUnauthorized());
        }

        login("ratelimit@salondesk.test", "wrong-password")
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("TOO_MANY_ATTEMPTS"));
    }

    @Test
    void ownerEndpointWithoutLoginReturns401() throws Exception {
        mockMvc.perform(get("/api/owner/salon"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    }

    @Test
    void userWhoMustChangePasswordGets403PasswordChangeRequiredOnOtherEndpoints() throws Exception {
        Cookie session = loginAndGetSession(ADMIN_EMAIL, ADMIN_PASSWORD);

        mockMvc.perform(get("/api/admin/salons").cookie(session))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("PASSWORD_CHANGE_REQUIRED"));
        mockMvc.perform(get("/api/auth/me").cookie(session)).andExpect(status().isOk());
    }

    @Test
    void changePasswordRejectsShortPasswordAndClearsFlagOnSuccess() throws Exception {
        Cookie session = loginAndGetSession(ADMIN_EMAIL, ADMIN_PASSWORD);

        changePassword(session, ADMIN_PASSWORD, "short")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        changePassword(session, "not-the-password", "a-new-long-password")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("WRONG_CURRENT_PASSWORD"));
        // A password change gives the session a new id, so the old cookie is replaced.
        session = changePassword(session, ADMIN_PASSWORD, "a-new-long-password")
                .andExpect(status().isNoContent())
                .andReturn().getResponse().getCookie("SESSION");

        mockMvc.perform(get("/api/auth/me").cookie(session))
                .andExpect(jsonPath("$.mustChangePassword").value(false));
        // Admin paths are no longer blocked; nothing is mapped at this one, so it is a plain 404.
        mockMvc.perform(get("/api/admin/no-such-page").cookie(session)).andExpect(status().isNotFound());
        login(ADMIN_EMAIL, "a-new-long-password").andExpect(status().isOk());
    }

    @Test
    void ownerGetsOwnerRoleButNotAdminAccess() throws Exception {
        UUID salonId = insertOwner("owner@salondesk.test");
        Cookie session = loginAndGetSession("owner@salondesk.test", OWNER_PASSWORD);

        mockMvc.perform(get("/api/auth/me").cookie(session))
                .andExpect(jsonPath("$.role").value("OWNER"))
                .andExpect(jsonPath("$.salonId").value(salonId.toString()));
        mockMvc.perform(get("/api/owner/no-such-page").cookie(session)).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/admin/salons").cookie(session))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void postWithoutCsrfTokenReturns403() throws Exception {
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(loginJson(ADMIN_EMAIL, ADMIN_PASSWORD)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("CSRF_TOKEN_INVALID"));
    }

    @Test
    void logoutInvalidatesSession() throws Exception {
        Cookie session = loginAndGetSession(ADMIN_EMAIL, ADMIN_PASSWORD);

        mockMvc.perform(post("/api/auth/logout").cookie(session).with(csrf())).andExpect(status().isNoContent());

        mockMvc.perform(get("/api/auth/me").cookie(session)).andExpect(status().isUnauthorized());
    }

    @Test
    void corsAllowsOnlyTheConfiguredOrigin() throws Exception {
        mockMvc.perform(options("/api/auth/login")
                        .header("Origin", "http://localhost:5173")
                        .header("Access-Control-Request-Method", "POST"))
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"))
                .andExpect(header().string("Access-Control-Allow-Credentials", "true"));
        mockMvc.perform(options("/api/auth/login")
                        .header("Origin", "https://evil.example")
                        .header("Access-Control-Request-Method", "POST"))
                .andExpect(status().isForbidden());
    }

    private ResultActions login(String email, String password) throws Exception {
        return mockMvc.perform(post("/api/auth/login").with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(loginJson(email, password)));
    }

    private Cookie loginAndGetSession(String email, String password) throws Exception {
        Cookie session = login(email, password)
                .andExpect(status().isOk())
                .andReturn().getResponse().getCookie("SESSION");
        assertThat(session).isNotNull();
        return session;
    }

    private ResultActions changePassword(Cookie session, String current, String next) throws Exception {
        return mockMvc.perform(post("/api/auth/password").cookie(session).with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"currentPassword\":\"" + current + "\",\"newPassword\":\"" + next + "\"}"));
    }

    private static String loginJson(String email, String password) {
        return "{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}";
    }

    /** Creates a salon and an owner login for it (password already changed). Returns the salon id. */
    private UUID insertOwner(String email) {
        UUID salonId = jdbc.queryForObject(
                "INSERT INTO salon (slug, name, phone) VALUES ('glamour-studio', 'Glamour', '9876543210') RETURNING id",
                UUID.class);
        UUID userId = jdbc.queryForObject(
                """
                INSERT INTO app_user (email, password_hash, full_name, must_change_password)
                VALUES (?, ?, 'Owner', false) RETURNING id
                """,
                UUID.class, email, passwordEncoder.encode(OWNER_PASSWORD));
        jdbc.update("INSERT INTO salon_member (salon_id, user_id, role) VALUES (?, ?, 'OWNER')", salonId, userId);
        return salonId;
    }
}
