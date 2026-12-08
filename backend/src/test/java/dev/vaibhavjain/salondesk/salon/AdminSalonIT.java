package dev.vaibhavjain.salondesk.salon;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;

import dev.vaibhavjain.salondesk.platform.testsupport.PostgresIT;
import jakarta.servlet.http.Cookie;

class AdminSalonIT extends PostgresIT {

    private Cookie admin;

    @BeforeEach
    void setUp() throws Exception {
        resetDatabase();
        admin = testUsers().loginAsAdmin();
    }

    @Test
    void adminCreatesSalonAndOwnerCanLogInWithTemporaryPassword() throws Exception {
        String body = createSalon(admin, salonJson("glamour-studio", "Owner@Glamour.test", null))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.slug").value("glamour-studio"))
                .andExpect(jsonPath("$.ownerEmail").value("owner@glamour.test"))
                .andReturn().getResponse().getContentAsString();
        String salonId = JsonPath.read(body, "$.salonId");
        String temporaryPassword = JsonPath.read(body, "$.temporaryPassword");

        assertThat(temporaryPassword).hasSize(14);
        Map<String, Object> salon =
                jdbc.queryForMap("SELECT timezone, status FROM salon WHERE slug = 'glamour-studio'");
        assertThat(salon).containsEntry("timezone", "Asia/Kolkata").containsEntry("status", "ACTIVE");
        String hash = jdbc.queryForObject(
                "SELECT password_hash FROM app_user WHERE email = 'owner@glamour.test'", String.class);
        assertThat(hash).doesNotContain(temporaryPassword);

        Cookie owner = testUsers().login("owner@glamour.test", temporaryPassword);
        mockMvc.perform(get("/api/auth/me").cookie(owner))
                .andExpect(jsonPath("$.mustChangePassword").value(true))
                .andExpect(jsonPath("$.role").value("OWNER"))
                .andExpect(jsonPath("$.salonId").value(salonId));
    }

    @Test
    void meShowsSalonIdAndOwnerRoleForOwner() throws Exception {
        Cookie owner = testUsers().loginAsNewOwner("bella-hair");
        String salonId = jdbc.queryForObject("SELECT id::text FROM salon WHERE slug = 'bella-hair'", String.class);

        mockMvc.perform(get("/api/auth/me").cookie(owner))
                .andExpect(jsonPath("$.role").value("OWNER"))
                .andExpect(jsonPath("$.salonId").value(salonId))
                .andExpect(jsonPath("$.platformAdmin").value(false));
    }

    @Test
    void nonAdminGets403() throws Exception {
        Cookie owner = testUsers().loginAsNewOwner("bella-hair");

        createSalon(owner, salonJson("another-salon", "x@another.test", null))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void duplicateSlugReturns409SlugTaken() throws Exception {
        createSalon(admin, salonJson("glamour-studio", "first@glamour.test", null)).andExpect(status().isCreated());

        createSalon(admin, salonJson("glamour-studio", "second@glamour.test", null))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SLUG_TAKEN"));
        assertThat(count("app_user WHERE email = 'second@glamour.test'")).isZero();
    }

    @Test
    void existingEmailReturns409EmailTakenAndCreatesNothing() throws Exception {
        createSalon(admin, salonJson("glamour-studio", "owner@glamour.test", null)).andExpect(status().isCreated());

        createSalon(admin, salonJson("second-salon", "OWNER@glamour.test", null))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("EMAIL_TAKEN"));
        assertThat(count("salon WHERE slug = 'second-salon'")).isZero();
    }

    @Test
    void invalidSlugReturns400() throws Exception {
        createSalon(admin, salonJson("Bad Slug!", "owner@bad.test", null))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.message").value(containsString("slug")));
    }

    @Test
    void invalidPhoneReturns400() throws Exception {
        String json = salonJson("glamour-studio", "owner@glamour.test", null).replace("9876543210", "12345");

        createSalon(admin, json)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("phone")));
    }

    @Test
    void invalidTimezoneReturns400() throws Exception {
        createSalon(admin, salonJson("glamour-studio", "owner@glamour.test", "Mars/Olympus"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_TIMEZONE"));
    }

    private ResultActions createSalon(Cookie session, String json) throws Exception {
        return mockMvc.perform(post("/api/admin/salons").cookie(session).with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json));
    }

    private static String salonJson(String slug, String ownerEmail, String timezone) {
        String zone = timezone == null ? "null" : "\"" + timezone + "\"";
        return """
                {"name":"Glamour Studio","slug":"%s","phone":"9876543210","address":"FC Road, Pune",
                 "timezone":%s,"ownerEmail":"%s","ownerName":"Priya Shah"}
                """.formatted(slug, zone, ownerEmail);
    }

    private int count(String fromWhere) {
        return jdbc.queryForObject("SELECT count(*) FROM " + fromWhere, Integer.class);
    }
}
