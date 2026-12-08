package dev.vaibhavjain.salondesk.salon;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import dev.vaibhavjain.salondesk.platform.testsupport.PostgresIT;
import jakarta.servlet.http.Cookie;

class OwnerSalonIT extends PostgresIT {

    private Cookie owner;

    @BeforeEach
    void setUp() throws Exception {
        resetDatabase();
        owner = testUsers().loginAsNewOwner("glamour-studio");
    }

    @Test
    void ownerReadsOwnSettingsWithDefaults() throws Exception {
        mockMvc.perform(get("/api/owner/salon").cookie(owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Salon glamour-studio"))
                .andExpect(jsonPath("$.phone").value("9876543210"))
                .andExpect(jsonPath("$.slotStepMin").value(15))
                .andExpect(jsonPath("$.bookingWindowDays").value(30))
                .andExpect(jsonPath("$.minNoticeMin").value(60))
                .andExpect(jsonPath("$.autoConfirm").value(true))
                .andExpect(jsonPath("$.pendingExpiryMin").value(120));
    }

    @Test
    void ownerUpdatesSettings() throws Exception {
        String body = settingsJson("Glamour Studio Pune", "9123456789", "FC Road, Pune", 20, 45, 30, false, 60);

        updateSettings(owner, body)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Glamour Studio Pune"))
                .andExpect(jsonPath("$.phone").value("9123456789"))
                .andExpect(jsonPath("$.address").value("FC Road, Pune"))
                .andExpect(jsonPath("$.slotStepMin").value(20))
                .andExpect(jsonPath("$.bookingWindowDays").value(45))
                .andExpect(jsonPath("$.minNoticeMin").value(30))
                .andExpect(jsonPath("$.autoConfirm").value(false))
                .andExpect(jsonPath("$.pendingExpiryMin").value(60));

        mockMvc.perform(get("/api/owner/salon").cookie(owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Glamour Studio Pune"))
                .andExpect(jsonPath("$.slotStepMin").value(20))
                .andExpect(jsonPath("$.autoConfirm").value(false));
    }

    @Test
    void slotStepOf7Returns400() throws Exception {
        String body = settingsJson("Glamour Studio", "9876543210", null, 7, 30, 60, true, 120);

        updateSettings(owner, body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_SLOT_STEP"));
    }

    @Test
    void missingNumberOrYesNoFieldIsRefusedNotDefaulted() throws Exception {
        // Without autoConfirm and minNoticeMin the request must fail, not quietly save false and 0.
        String body = """
                {"name":"Glamour Studio","phone":"9876543210","slotStepMin":15,"bookingWindowDays":30,
                 "pendingExpiryMin":120}
                """;

        updateSettings(owner, body).andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/owner/salon").cookie(owner))
                .andExpect(jsonPath("$.autoConfirm").value(true))
                .andExpect(jsonPath("$.minNoticeMin").value(60));
    }

    @Test
    void invalidFieldRangesReturn400() throws Exception {
        updateSettings(owner, settingsJson("Glamour Studio", "12345", null, 15, 30, 60, true, 120))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));

        updateSettings(owner, settingsJson("Glamour Studio", "9876543210", null, 15, 91, 60, true, 120))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));

        updateSettings(owner, settingsJson("Glamour Studio", "9876543210", null, 15, 30, -1, true, 120))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));

        updateSettings(owner, settingsJson("Glamour Studio", "9876543210", null, 15, 30, 60, true, 10))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    @Test
    void staffUserGets403() throws Exception {
        Cookie staff = testUsers().loginAsNewStaff("glamour-studio", "staff@glamour-studio.test");

        mockMvc.perform(get("/api/owner/salon").cookie(staff))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        updateSettings(staff, settingsJson("Hacked", "9876543210", null, 15, 30, 60, true, 120))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void bodyWithSalonIdOrSlugFieldDoesNotChangeThem() throws Exception {
        Map<String, Object> before = jdbc.queryForMap(
                "SELECT id, slug, status, timezone FROM salon WHERE slug = 'glamour-studio'");
        String jsonWithExtraFields = """
                {
                  "salonId": "%s",
                  "slug": "hacked-slug",
                  "status": "SUSPENDED",
                  "timezone": "America/New_York",
                  "name": "Renamed Studio",
                  "phone": "9876543210",
                  "address": "MG Road",
                  "slotStepMin": 10,
                  "bookingWindowDays": 14,
                  "minNoticeMin": 120,
                  "autoConfirm": false,
                  "pendingExpiryMin": 45
                }
                """.formatted(UUID.randomUUID());

        updateSettings(owner, jsonWithExtraFields)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Renamed Studio"));

        Map<String, Object> after = jdbc.queryForMap(
                "SELECT id, slug, status, timezone FROM salon WHERE id = ?", before.get("id"));
        assertThat(after).isEqualTo(before);
    }

    @Test
    void anotherSalonOwnerReadsOnlyOwnSalon() throws Exception {
        updateSettings(owner, settingsJson("Salon A Updated", "9876543210", "Addr A", 10, 15, 30, false, 60))
                .andExpect(status().isOk());

        Cookie ownerB = testUsers().loginAsNewOwner("salon-b");
        mockMvc.perform(get("/api/owner/salon").cookie(ownerB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Salon salon-b"))
                .andExpect(jsonPath("$.slotStepMin").value(15));
    }

    private ResultActions updateSettings(Cookie session, String json) throws Exception {
        return mockMvc.perform(put("/api/owner/salon").cookie(session).with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json));
    }

    private static String settingsJson(String name, String phone, String address, int slotStepMin,
            int bookingWindowDays, int minNoticeMin, boolean autoConfirm, int pendingExpiryMin) {
        String addr = address == null ? "null" : "\"" + address + "\"";
        return """
                {
                  "name": "%s",
                  "phone": "%s",
                  "address": %s,
                  "slotStepMin": %d,
                  "bookingWindowDays": %d,
                  "minNoticeMin": %d,
                  "autoConfirm": %s,
                  "pendingExpiryMin": %d
                }
                """.formatted(name, phone, addr, slotStepMin, bookingWindowDays, minNoticeMin,
                autoConfirm, pendingExpiryMin);
    }
}
