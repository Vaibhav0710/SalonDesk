package dev.vaibhavjain.salondesk.availability;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import com.jayway.jsonpath.JsonPath;

import dev.vaibhavjain.salondesk.platform.testsupport.PostgresIT;
import jakarta.servlet.http.Cookie;

class AvailabilityIT extends PostgresIT {

    private Cookie owner;
    private UUID salonId;
    private String haircutId;

    @BeforeEach
    void setUp() throws Exception {
        resetDatabase();
        owner = testUsers().loginAsNewOwner("glamour-studio");
        salonId = jdbc.queryForObject("SELECT id FROM salon WHERE slug = 'glamour-studio'", UUID.class);
        haircutId = createService(owner, "Haircut", "400", 30);
    }

    @Test
    void returnsFreeSlotsForChosenStylistMinusBookingsAndTimeOff() throws Exception {
        String raviId = createStaff(owner, "Ravi", 0);
        linkServices(owner, raviId, haircutId);
        // Tuesday 2026-12-15: 10:00-13:00
        setHours(owner, raviId, 2, "10:00", "13:00");
        // Time off 10:30-11:00 IST (05:00-05:30Z)
        addTimeOff(owner, raviId, "2026-12-15T10:30:00", "2026-12-15T11:00:00", "Break");
        // Confirmed booking 11:30-12:30 IST (06:00-07:00Z)
        insertBooking(raviId, "9000000001", "2026-12-15T06:00:00Z", "2026-12-15T07:00:00Z", "CONFIRMED", null);

        mockMvc.perform(get("/api/public/salons/glamour-studio/availability")
                        .param("date", "2026-12-15")
                        .param("services", haircutId)
                        .param("staff", raviId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.date").value("2026-12-15"))
                .andExpect(jsonPath("$.durationMin").value(30))
                .andExpect(jsonPath("$.slots[*].time",
                        contains("10:00:00", "11:00:00", "12:30:00")))
                .andExpect(jsonPath("$.slots[0].startsAt").value("2026-12-15T04:30:00Z"))
                .andExpect(jsonPath("$.slots[0].staffIds", contains(raviId)));
    }

    @Test
    void anyStylistListsEveryFreeStylistLeastBusyFirst() throws Exception {
        String raviId = createStaff(owner, "Ravi", 0);
        String meeraId = createStaff(owner, "Meera", 1);
        linkServices(owner, raviId, haircutId);
        linkServices(owner, meeraId, haircutId);
        setHours(owner, raviId, 2, "10:00", "12:00");
        setHours(owner, meeraId, 2, "10:00", "12:00");

        // Ravi has 1 active booking (10:00-10:30 IST = 04:30-05:00Z); Meera has 0.
        insertBooking(raviId, "9000000002", "2026-12-15T04:30:00Z", "2026-12-15T05:00:00Z", "CONFIRMED", null);

        // At 10:00 only Meera is free; at 10:30 both are free, Meera first (0 bookings < 1 booking).
        mockMvc.perform(get("/api/public/salons/glamour-studio/availability")
                        .param("date", "2026-12-15")
                        .param("services", haircutId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.slots[0].time").value("10:00:00"))
                .andExpect(jsonPath("$.slots[0].staffIds", contains(meeraId)))
                .andExpect(jsonPath("$.slots[2].time").value("10:30:00"))
                .andExpect(jsonPath("$.slots[2].staffIds", contains(meeraId, raviId)));
    }

    @Test
    void todayRespectsMinimumNotice() throws Exception {
        // Test clock is Monday 2026-12-14 09:00 IST; default minNoticeMin = 60 -> earliest 10:00 IST.
        String raviId = createStaff(owner, "Ravi", 0);
        linkServices(owner, raviId, haircutId);
        setHours(owner, raviId, 1, "09:00", "11:00");

        mockMvc.perform(get("/api/public/salons/glamour-studio/availability")
                        .param("date", "2026-12-14")
                        .param("services", haircutId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.slots[0].time").value("10:00:00"))
                .andExpect(jsonPath("$.slots[*].time", not(hasItem("09:45:00"))));
    }

    @Test
    void overduePendingBookingDoesNotBlock() throws Exception {
        String raviId = createStaff(owner, "Ravi", 0);
        linkServices(owner, raviId, haircutId);
        setHours(owner, raviId, 2, "10:00", "11:00");
        // PENDING expired 10 minutes before test clock (2026-12-14T03:20:00Z < 03:30:00Z)
        insertBooking(raviId, "9000000003", "2026-12-15T04:30:00Z", "2026-12-15T05:00:00Z",
                "PENDING", "2026-12-14T03:20:00Z");

        mockMvc.perform(get("/api/public/salons/glamour-studio/availability")
                        .param("date", "2026-12-15")
                        .param("services", haircutId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.slots[*].time", hasItem("10:00:00")));
    }

    @Test
    void dateAfterWindowReturnsEmptyAndLastWindowDayHasSlots() throws Exception {
        // 2026-12-14 + 30 days = Wednesday 2027-01-13 (dayOfWeek = 3)
        String raviId = createStaff(owner, "Ravi", 0);
        linkServices(owner, raviId, haircutId);
        // PUT /hours replaces the whole week, so both days go in one request.
        mockMvc.perform(put("/api/owner/staff/" + raviId + "/hours").cookie(owner).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"blocks\":[{\"dayOfWeek\":3,\"start\":\"10:00\",\"end\":\"11:00\"},"
                                + "{\"dayOfWeek\":4,\"start\":\"10:00\",\"end\":\"11:00\"}]}"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/public/salons/glamour-studio/availability")
                        .param("date", "2027-01-13")
                        .param("services", haircutId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.slots", hasSize(3)));

        mockMvc.perform(get("/api/public/salons/glamour-studio/availability")
                        .param("date", "2027-01-14")
                        .param("services", haircutId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.slots", empty()));
    }

    @Test
    void stylistWhoCannotDoAllServicesReturns400() throws Exception {
        String facialId = createService(owner, "Facial", "800", 45);
        String raviId = createStaff(owner, "Ravi", 0);
        linkServices(owner, raviId, haircutId);

        mockMvc.perform(get("/api/public/salons/glamour-studio/availability")
                        .param("date", "2026-12-15")
                        .param("services", haircutId + "," + facialId)
                        .param("staff", raviId))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("STYLIST_CANNOT_DO_SERVICES"));
    }

    @Test
    void sameServiceTwiceReturns400() throws Exception {
        mockMvc.perform(get("/api/public/salons/glamour-studio/availability")
                        .param("date", "2026-12-15")
                        .param("services", haircutId + "," + haircutId))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_SERVICES"));
    }

    @Test
    void otherSalonServiceReturns404() throws Exception {
        Cookie ownerB = testUsers().loginAsNewOwner("other-salon");
        String otherServiceId = createService(ownerB, "Facial", "800", 45);

        mockMvc.perform(get("/api/public/salons/glamour-studio/availability")
                        .param("date", "2026-12-15")
                        .param("services", otherServiceId))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void suspendedSalonReturns404() throws Exception {
        jdbc.update("UPDATE salon SET status = 'SUSPENDED' WHERE id = ?", salonId);

        mockMvc.perform(get("/api/public/salons/glamour-studio/availability")
                        .param("date", "2026-12-15")
                        .param("services", haircutId))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    private String createService(Cookie session, String name, String price, int durationMin) throws Exception {
        String body = mockMvc.perform(post("/api/owner/services").cookie(session).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"%s\",\"category\":\"Hair\",\"priceRupees\":%s,\"durationMin\":%d}"
                                .formatted(name, price, durationMin)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.id");
    }

    private String createStaff(Cookie session, String name, int displayOrder) throws Exception {
        String body = mockMvc.perform(post("/api/owner/staff").cookie(session).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"%s\",\"active\":true,\"displayOrder\":%d}"
                                .formatted(name, displayOrder)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.id");
    }

    private void linkServices(Cookie session, String staffId, String serviceId) throws Exception {
        mockMvc.perform(put("/api/owner/staff/" + staffId + "/services").cookie(session).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("[\"" + serviceId + "\"]"))
                .andExpect(status().isOk());
    }

    private void setHours(Cookie session, String staffId, int dayOfWeek, String start, String end) throws Exception {
        mockMvc.perform(put("/api/owner/staff/" + staffId + "/hours").cookie(session).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"blocks\":[{\"dayOfWeek\":%d,\"start\":\"%s\",\"end\":\"%s\"}]}"
                                .formatted(dayOfWeek, start, end)))
                .andExpect(status().isOk());
    }

    private void addTimeOff(Cookie session, String staffId, String startsAt, String endsAt, String reason)
            throws Exception {
        mockMvc.perform(post("/api/owner/staff/" + staffId + "/time-off").cookie(session).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"startsAt\":\"%s\",\"endsAt\":\"%s\",\"reason\":\"%s\"}"
                                .formatted(startsAt, endsAt, reason)))
                .andExpect(status().isCreated());
    }

    private void insertBooking(String staffId, String phone, String startsAt, String endsAt,
            String status, String expiresAt) {
        UUID customerId = jdbc.queryForObject(
                "INSERT INTO customer (salon_id, phone, name) VALUES (?, ?, 'Customer') RETURNING id",
                UUID.class, salonId, phone);
        jdbc.update(
                """
                INSERT INTO booking (salon_id, staff_id, customer_id, starts_at, ends_at, status, source,
                                     total_paise, expires_at)
                VALUES (?, ?, ?, ?::timestamptz, ?::timestamptz, ?, 'ONLINE', 40000, ?::timestamptz)
                """,
                salonId, UUID.fromString(staffId), customerId, startsAt, endsAt, status, expiresAt);
    }
}
