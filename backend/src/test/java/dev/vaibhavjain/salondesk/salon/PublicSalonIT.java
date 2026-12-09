package dev.vaibhavjain.salondesk.salon;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import com.jayway.jsonpath.JsonPath;

import dev.vaibhavjain.salondesk.platform.testsupport.PostgresIT;
import jakarta.servlet.http.Cookie;

class PublicSalonIT extends PostgresIT {

    private Cookie owner;

    @BeforeEach
    void setUp() throws Exception {
        resetDatabase();
        owner = testUsers().loginAsNewOwner("glamour-studio");
    }

    @Test
    void showsActiveServicesAndStylistsWithoutLogin() throws Exception {
        String haircutId = createService("Haircut", "400", 30);
        String facialId = createService("Facial", "800", 45);
        String oldServiceId = createService("Old Spa", "999", 60);

        String raviId = createStaff("Ravi", "9876543211", true, 1);
        String anitaId = createStaff("Anita", "9876543212", true, 1);
        String inactiveStaffId = createStaff("Former", "9876543213", false, 0);

        linkServices(raviId, "[\"" + haircutId + "\",\"" + oldServiceId + "\"]");
        linkServices(anitaId, "[\"" + haircutId + "\",\"" + facialId + "\"]");
        linkServices(inactiveStaffId, "[\"" + haircutId + "\"]");

        mockMvc.perform(post("/api/owner/services/" + oldServiceId + "/deactivate").cookie(owner).with(csrf()))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/public/salons/glamour-studio"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Salon glamour-studio"))
                .andExpect(jsonPath("$.phone").value("9876543210"))
                .andExpect(jsonPath("$.timezone").value("Asia/Kolkata"))
                .andExpect(jsonPath("$.bookingWindowDays").value(30))
                .andExpect(jsonPath("$.services", hasSize(2)))
                .andExpect(jsonPath("$.services[*].name", contains("Facial", "Haircut")))
                .andExpect(jsonPath("$.stylists", hasSize(2)))
                .andExpect(jsonPath("$.stylists[*].name", contains("Anita", "Ravi")))
                .andExpect(jsonPath("$.stylists[0].serviceIds", containsInAnyOrder(haircutId, facialId)))
                .andExpect(jsonPath("$.stylists[1].serviceIds", contains(haircutId)));
    }

    @Test
    void responseNeverContainsStylistPhone() throws Exception {
        createStaff("Ravi", "9811122233", true, 0);

        String body = mockMvc.perform(get("/api/public/salons/glamour-studio"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(body).doesNotContain("9811122233");
    }

    @Test
    void unknownSlugReturns404() throws Exception {
        mockMvc.perform(get("/api/public/salons/does-not-exist"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void suspendedSalonReturns404() throws Exception {
        jdbc.update("UPDATE salon SET status = 'SUSPENDED' WHERE slug = 'glamour-studio'");

        mockMvc.perform(get("/api/public/salons/glamour-studio"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void testClockStartsOnMonday0900Ist() {
        assertThat(clock.instant()).isEqualTo(Instant.parse("2026-12-14T03:30:00Z"));
        clock.advance(Duration.ofHours(2));
        assertThat(clock.instant()).isEqualTo(Instant.parse("2026-12-14T05:30:00Z"));
        resetDatabase();
        assertThat(clock.instant()).isEqualTo(Instant.parse("2026-12-14T03:30:00Z"));
    }

    private String createService(String name, String priceRupees, int durationMin) throws Exception {
        String body = mockMvc.perform(post("/api/owner/services").cookie(owner).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"%s\",\"category\":\"Hair\",\"priceRupees\":%s,\"durationMin\":%d}"
                                .formatted(name, priceRupees, durationMin)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.id");
    }

    private String createStaff(String name, String phone, boolean active, int displayOrder) throws Exception {
        String body = mockMvc.perform(post("/api/owner/staff").cookie(owner).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"%s\",\"phone\":\"%s\",\"active\":%s,\"displayOrder\":%d}"
                                .formatted(name, phone, active, displayOrder)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.id");
    }

    private void linkServices(String staffId, String serviceIdsJson) throws Exception {
        mockMvc.perform(put("/api/owner/staff/" + staffId + "/services").cookie(owner).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(serviceIdsJson))
                .andExpect(status().isOk());
    }
}
