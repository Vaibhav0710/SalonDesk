package dev.vaibhavjain.salondesk.platform.testsupport;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import dev.vaibhavjain.salondesk.salon.SalonSetupService;
import dev.vaibhavjain.salondesk.salon.dto.CreateSalonRequest;
import dev.vaibhavjain.salondesk.salon.dto.SalonCreatedResponse;
import jakarta.servlet.http.Cookie;

/**
 * Logs test users in and returns their session cookie. Passwords are marked as already changed,
 * so the users can call every endpoint their role allows.
 */
public class TestUsers {

    public static final String ADMIN_EMAIL = "admin@salondesk.test";
    public static final String ADMIN_PASSWORD = "test-admin-password";

    private final MockMvc mockMvc;
    private final JdbcTemplate jdbc;
    private final SalonSetupService salonSetup;

    TestUsers(MockMvc mockMvc, JdbcTemplate jdbc, SalonSetupService salonSetup) {
        this.mockMvc = mockMvc;
        this.jdbc = jdbc;
        this.salonSetup = salonSetup;
    }

    /** The platform admin. Needs the admin account to exist (see PostgresIT.resetDatabase()). */
    public Cookie loginAsAdmin() throws Exception {
        jdbc.update("UPDATE app_user SET must_change_password = false WHERE email = ?", ADMIN_EMAIL);
        return login(ADMIN_EMAIL, ADMIN_PASSWORD);
    }

    /** Creates a salon with this slug and an owner "owner@<slug>.test", then logs the owner in. */
    public Cookie loginAsNewOwner(String slug) throws Exception {
        String email = "owner@" + slug + ".test";
        SalonCreatedResponse created = salonSetup.createSalon(new CreateSalonRequest(
                "Salon " + slug, slug, "9876543210", null, null, email, "Owner " + slug));
        jdbc.update("UPDATE app_user SET must_change_password = false WHERE email = ?", email);
        return login(email, created.temporaryPassword());
    }

    public Cookie login(String email, String password) throws Exception {
        return mockMvc.perform(post("/api/auth/login").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getCookie("SESSION");
    }
}
