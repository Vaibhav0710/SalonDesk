package dev.vaibhavjain.salondesk.booking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

import com.jayway.jsonpath.JsonPath;

import dev.vaibhavjain.salondesk.platform.testsupport.PostgresIT;
import jakarta.servlet.http.Cookie;

class PendingExpiryIT extends PostgresIT {

    @Autowired
    private BookingService bookingService;

    private UUID salonId;
    private UUID staffId;
    private UUID customerId;

    @BeforeEach
    void setUp() throws Exception {
        resetDatabase();
        Cookie owner = testUsers().loginAsNewOwner("glamour-studio");
        salonId = jdbc.queryForObject("SELECT id FROM salon WHERE slug = 'glamour-studio'", UUID.class);
        String staffBody = mockMvc.perform(post("/api/owner/staff").cookie(owner).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Ravi\",\"active\":true,\"displayOrder\":0}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        staffId = UUID.fromString(JsonPath.read(staffBody, "$.id"));
        customerId = jdbc.queryForObject(
                "INSERT INTO customer (salon_id, phone, name) VALUES (?, '9876543210', 'Priya') RETURNING id",
                UUID.class, salonId);
    }

    @Test
    void expireOverdueExpiresOnlyOverduePending() {
        UUID overduePendingId = insertBooking(
                "2026-12-15T04:30:00Z", "2026-12-15T05:00:00Z", "PENDING", "2026-12-14T03:29:00Z");
        UUID futurePendingId = insertBooking(
                "2026-12-15T05:30:00Z", "2026-12-15T06:00:00Z", "PENDING", "2026-12-14T05:30:00Z");
        UUID confirmedId = insertBooking(
                "2026-12-15T06:30:00Z", "2026-12-15T07:00:00Z", "CONFIRMED", null);

        int updated = bookingService.expireOverdue(clock.instant());

        assertThat(updated).isEqualTo(1);
        assertThat(statusOf(overduePendingId)).isEqualTo("EXPIRED");
        assertThat(statusOf(futurePendingId)).isEqualTo("PENDING");
        assertThat(statusOf(confirmedId)).isEqualTo("CONFIRMED");
    }

    private UUID insertBooking(String startsAt, String endsAt, String status, String expiresAt) {
        return jdbc.queryForObject(
                """
                INSERT INTO booking (salon_id, staff_id, customer_id, starts_at, ends_at, status, source,
                                     total_paise, expires_at)
                VALUES (?, ?, ?, ?::timestamptz, ?::timestamptz, ?, 'ONLINE', 40000, ?::timestamptz)
                RETURNING id
                """,
                UUID.class, salonId, staffId, customerId, startsAt, endsAt, status, expiresAt);
    }

    private String statusOf(UUID bookingId) {
        return jdbc.queryForObject("SELECT status FROM booking WHERE id = ?", String.class, bookingId);
    }
}
