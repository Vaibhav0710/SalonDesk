package dev.vaibhavjain.salondesk.staff;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;

import dev.vaibhavjain.salondesk.platform.testsupport.PostgresIT;
import dev.vaibhavjain.salondesk.staff.dto.HoursBlock;
import jakarta.servlet.http.Cookie;

class OwnerStaffIT extends PostgresIT {

    @Autowired
    private StaffService staffService;

    private Cookie ownerA;
    private Cookie ownerB;

    @BeforeEach
    void setUp() throws Exception {
        resetDatabase();
        ownerA = testUsers().loginAsNewOwner("salon-a");
        ownerB = testUsers().loginAsNewOwner("salon-b");
    }

    @Test
    void ownerCreatesStaffAndSetsServicesAndHours() throws Exception {
        String serviceId = createService(ownerA, "Haircut", "400", 30);
        String staffId = createStaff(ownerA, "Ravi Kumar", "9876543211", 1);

        mockMvc.perform(put("/api/owner/staff/" + staffId + "/services").cookie(ownerA).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("[\"" + serviceId + "\"]"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.serviceIds", contains(serviceId)));

        String hoursJson = """
                {
                  "blocks": [
                    {"dayOfWeek": 1, "start": "10:00", "end": "14:00"},
                    {"dayOfWeek": 1, "start": "15:00", "end": "19:00"},
                    {"dayOfWeek": 2, "start": "10:00", "end": "18:00"}
                  ]
                }
                """;
        mockMvc.perform(put("/api/owner/staff/" + staffId + "/hours").cookie(ownerA).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(hoursJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.weeklyHours", hasSize(3)))
                .andExpect(jsonPath("$.weeklyHours[0].dayOfWeek").value(1))
                .andExpect(jsonPath("$.weeklyHours[0].start").value("10:00:00"));

        // Replacing hours overwrites the whole week cleanly.
        String replacedHours = """
                {
                  "blocks": [
                    {"dayOfWeek": 3, "start": "11:00", "end": "16:00"}
                  ]
                }
                """;
        mockMvc.perform(put("/api/owner/staff/" + staffId + "/hours").cookie(ownerA).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(replacedHours))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.weeklyHours", hasSize(1)))
                .andExpect(jsonPath("$.weeklyHours[0].dayOfWeek").value(3));

        mockMvc.perform(put("/api/owner/staff/" + staffId).cookie(ownerA).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Ravi K\",\"phone\":\"9876543212\",\"active\":true,\"displayOrder\":2}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Ravi K"))
                .andExpect(jsonPath("$.displayOrder").value(2));

        mockMvc.perform(get("/api/owner/staff").cookie(ownerA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(staffId));
    }

    @Test
    void linkingAnotherSalonsServiceReturns404() throws Exception {
        String staffA = createStaff(ownerA, "Ravi", "9876543211", 0);
        String ownService = createService(ownerA, "Haircut", "400", 30);
        String salonBService = createService(ownerB, "Facial", "900", 45);

        mockMvc.perform(put("/api/owner/staff/" + staffA + "/services").cookie(ownerA).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("[\"" + ownService + "\"]"))
                .andExpect(status().isOk());

        mockMvc.perform(put("/api/owner/staff/" + staffA + "/services").cookie(ownerA).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("[\"" + salonBService + "\"]"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));

        mockMvc.perform(get("/api/owner/staff/" + staffA).cookie(ownerA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.serviceIds", contains(ownService)));
    }

    @Test
    void otherSalonOwnerGets404OnStaffEndpoints() throws Exception {
        String staffA = createStaff(ownerA, "Ravi", "9876543211", 0);
        String timeOffId = createTimeOff(ownerA, staffA, "2026-12-15T10:00:00", "2026-12-15T12:00:00", "Lunch");

        mockMvc.perform(get("/api/owner/staff/" + staffA).cookie(ownerB))
                .andExpect(status().isNotFound());
        mockMvc.perform(put("/api/owner/staff/" + staffA).cookie(ownerB).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Hack\",\"phone\":null,\"active\":true,\"displayOrder\":0}"))
                .andExpect(status().isNotFound());
        mockMvc.perform(put("/api/owner/staff/" + staffA + "/services").cookie(ownerB).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("[]"))
                .andExpect(status().isNotFound());
        mockMvc.perform(put("/api/owner/staff/" + staffA + "/hours").cookie(ownerB).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"blocks\":[]}"))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/owner/staff/" + staffA + "/time-off").cookie(ownerB))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/api/owner/staff/" + staffA + "/time-off").cookie(ownerB).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"startsAt\":\"2026-12-15T10:00:00\",\"endsAt\":\"2026-12-15T11:00:00\"}"))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/owner/staff/" + staffA + "/time-off/" + timeOffId).cookie(ownerB).with(csrf()))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/api/owner/staff/" + staffA + "/login").cookie(ownerB).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"hack@salon-b.test\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void timeOffIsStoredInUtcFromSalonLocalTime() throws Exception {
        String staffId = createStaff(ownerA, "Ravi", null, 0);
        String timeOffId = createTimeOff(
                ownerA, staffId, "2026-12-15T10:00:00", "2026-12-15T12:30:00", "Doctor visit");

        Instant storedStart = jdbc.queryForObject(
                "SELECT starts_at FROM staff_time_off WHERE id = ?", Instant.class, UUID.fromString(timeOffId));
        Instant storedEnd = jdbc.queryForObject(
                "SELECT ends_at FROM staff_time_off WHERE id = ?", Instant.class, UUID.fromString(timeOffId));

        assertThat(storedStart).isEqualTo(Instant.parse("2026-12-15T04:30:00Z"));
        assertThat(storedEnd).isEqualTo(Instant.parse("2026-12-15T07:00:00Z"));

        mockMvc.perform(get("/api/owner/staff/" + staffId + "/time-off").cookie(ownerA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].reason").value("Doctor visit"));

        mockMvc.perform(delete("/api/owner/staff/" + staffId + "/time-off/" + timeOffId).cookie(ownerA).with(csrf()))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/owner/staff/" + staffId + "/time-off").cookie(ownerA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void timeOffEndingBeforeStartReturns400() throws Exception {
        String staffId = createStaff(ownerA, "Ravi", null, 0);

        mockMvc.perform(post("/api/owner/staff/" + staffId + "/time-off").cookie(ownerA).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"startsAt\":\"2026-12-15T14:00:00\",\"endsAt\":\"2026-12-15T10:00:00\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("TIME_OFF_INVALID"));
    }

    @Test
    void staffLoginCanSeeMeWithStaffRoleButGets403OnOwnerEndpoints() throws Exception {
        String staffId = createStaff(ownerA, "Meera", "9876543215", 0);

        String loginBody = mockMvc.perform(post("/api/owner/staff/" + staffId + "/login").cookie(ownerA).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"Meera@Salon-A.test\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("meera@salon-a.test"))
                .andExpect(jsonPath("$.temporaryPassword").isNotEmpty())
                .andReturn().getResponse().getContentAsString();

        String temporaryPassword = JsonPath.read(loginBody, "$.temporaryPassword");
        assertThat(temporaryPassword).hasSize(14);

        // Creating a second login for the same staff fails with 409 STAFF_HAS_LOGIN.
        mockMvc.perform(post("/api/owner/staff/" + staffId + "/login").cookie(ownerA).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"meera2@salon-a.test\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("STAFF_HAS_LOGIN"));

        // Creating a login with an existing email for another staff fails with 409 EMAIL_TAKEN.
        String otherStaff = createStaff(ownerA, "Anita", null, 1);
        mockMvc.perform(post("/api/owner/staff/" + otherStaff + "/login").cookie(ownerA).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"meera@salon-a.test\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("EMAIL_TAKEN"));

        mockMvc.perform(get("/api/owner/staff/" + staffId).cookie(ownerA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hasLogin").value(true));

        Cookie staffSession = testUsers().login("meera@salon-a.test", temporaryPassword);
        // Change password first so PasswordChangeRequiredFilter does not mask the role check.
        staffSession = mockMvc.perform(post("/api/auth/password").cookie(staffSession).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"" + temporaryPassword
                                + "\",\"newPassword\":\"staff-new-pass-1\"}"))
                .andExpect(status().isNoContent())
                .andReturn().getResponse().getCookie("SESSION");

        mockMvc.perform(get("/api/auth/me").cookie(staffSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("STAFF"));

        mockMvc.perform(get("/api/owner/salon").cookie(staffSession))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        mockMvc.perform(get("/api/owner/staff").cookie(staffSession))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/owner/staff").cookie(staffSession).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Hack\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/owner/staff/" + staffId).cookie(staffSession))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/owner/staff/" + staffId).cookie(staffSession).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Hack\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/owner/staff/" + staffId + "/services").cookie(staffSession).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("[]"))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/owner/staff/" + staffId + "/hours").cookie(staffSession).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"blocks\":[]}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/owner/staff/" + staffId + "/time-off").cookie(staffSession))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/owner/staff/" + staffId + "/time-off").cookie(staffSession).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"startsAt\":\"2026-12-15T10:00:00\",\"endsAt\":\"2026-12-15T11:00:00\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/owner/staff/" + staffId + "/time-off/" + UUID.randomUUID())
                        .cookie(staffSession).with(csrf()))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/owner/staff/" + otherStaff + "/login").cookie(staffSession).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"x@salon-a.test\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void deactivatedServiceIsListedAsInactiveAndStillLinkedToStaff() throws Exception {
        String serviceId = createService(ownerA, "Haircut", "400", 30);
        String staffId = createStaff(ownerA, "Ravi", null, 0);

        mockMvc.perform(put("/api/owner/staff/" + staffId + "/services").cookie(ownerA).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("[\"" + serviceId + "\"]"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/owner/services/" + serviceId + "/deactivate").cookie(ownerA).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));

        mockMvc.perform(get("/api/owner/services").cookie(ownerA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(serviceId))
                .andExpect(jsonPath("$[0].active").value(false));

        mockMvc.perform(get("/api/owner/staff/" + staffId).cookie(ownerA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.serviceIds", contains(serviceId)));
    }

    @Test
    void week2AvailabilityHelpersReturnWeeklyHoursTimeOffAndCanDoAll() throws Exception {
        String haircutId = createService(ownerA, "Haircut", "400", 30);
        String facialId = createService(ownerA, "Facial", "800", 45);
        String staffId = createStaff(ownerA, "Ravi", null, 0);

        mockMvc.perform(put("/api/owner/staff/" + staffId + "/services").cookie(ownerA).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("[\"" + haircutId + "\"]"))
                .andExpect(status().isOk());

        mockMvc.perform(put("/api/owner/staff/" + staffId + "/hours").cookie(ownerA).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"blocks\":[{\"dayOfWeek\":1,\"start\":\"10:00\",\"end\":\"14:00\"}]}"))
                .andExpect(status().isOk());

        createTimeOff(ownerA, staffId, "2026-12-15T10:00:00", "2026-12-15T12:00:00", "Break");

        UUID staffUuid = UUID.fromString(staffId);
        List<HoursBlock> hours = staffService.weeklyHours(staffUuid);
        assertThat(hours).containsExactly(new HoursBlock(1, LocalTime.of(10, 0), LocalTime.of(14, 0)));

        List<TimeOff> overlapping = staffService.timeOff(
                staffUuid, Instant.parse("2026-12-15T05:00:00Z"), Instant.parse("2026-12-15T06:00:00Z"));
        assertThat(overlapping).hasSize(1);
        List<TimeOff> nonOverlapping = staffService.timeOff(
                staffUuid, Instant.parse("2026-12-15T06:30:00Z"), Instant.parse("2026-12-15T08:00:00Z"));
        assertThat(nonOverlapping).isEmpty();

        assertThat(staffService.canDoAll(staffUuid, List.of(UUID.fromString(haircutId)))).isTrue();
        assertThat(staffService.canDoAll(staffUuid, List.of(UUID.fromString(haircutId), UUID.fromString(facialId))))
                .isFalse();
    }

    private String createService(Cookie session, String name, String priceRupees, int durationMin) throws Exception {
        String body = mockMvc.perform(post("/api/owner/services").cookie(session).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"%s\",\"category\":\"Hair\",\"priceRupees\":%s,\"durationMin\":%d}"
                                .formatted(name, priceRupees, durationMin)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.id");
    }

    private String createStaff(Cookie session, String name, String phone, int displayOrder) throws Exception {
        String phoneJson = phone == null ? "null" : "\"" + phone + "\"";
        String body = mockMvc.perform(post("/api/owner/staff").cookie(session).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"%s\",\"phone\":%s,\"active\":true,\"displayOrder\":%d}"
                                .formatted(name, phoneJson, displayOrder)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.id");
    }

    private String createTimeOff(Cookie session, String staffId, String startsAt, String endsAt, String reason)
            throws Exception {
        String reasonJson = reason == null ? "null" : "\"" + reason + "\"";
        ResultActions result = mockMvc.perform(post("/api/owner/staff/" + staffId + "/time-off")
                        .cookie(session).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"startsAt\":\"%s\",\"endsAt\":\"%s\",\"reason\":%s}"
                                .formatted(startsAt, endsAt, reasonJson)))
                .andExpect(status().isCreated());
        return JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.id");
    }
}
