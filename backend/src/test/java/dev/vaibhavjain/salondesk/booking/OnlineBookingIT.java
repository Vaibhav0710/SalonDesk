package dev.vaibhavjain.salondesk.booking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;

import dev.vaibhavjain.salondesk.platform.testsupport.PostgresIT;
import jakarta.servlet.http.Cookie;

class OnlineBookingIT extends PostgresIT {

    private Cookie owner;
    private UUID salonId;
    private String haircutId;
    private String facialId;
    private String raviId;

    @BeforeEach
    void setUp() throws Exception {
        resetDatabase();
        owner = testUsers().loginAsNewOwner("glamour-studio");
        salonId = jdbc.queryForObject("SELECT id FROM salon WHERE slug = 'glamour-studio'", UUID.class);
        haircutId = createService(owner, "Haircut", "300", 30);
        facialId = createService(owner, "Facial", "499.50", 45);
        raviId = createStaff(owner, "Ravi", 0);
        linkServices(owner, raviId, "[\"" + haircutId + "\",\"" + facialId + "\"]");
        // Monday 10:00-19:00 and Tuesday 10:00-19:00
        setHours(owner, raviId, """
                {"blocks":[
                  {"dayOfWeek":1,"start":"10:00","end":"19:00"},
                  {"dayOfWeek":2,"start":"10:00","end":"19:00"}
                ]}
                """);
    }

    @Test
    void bookingWithAutoConfirmIsConfirmedAndPriceComesFromServer() throws Exception {
        String body = """
                {
                  "serviceIds": ["%s", "%s"],
                  "staffId": "%s",
                  "date": "2026-12-15",
                  "time": "10:00",
                  "customerName": "Priya Sharma",
                  "phone": "9876543210",
                  "notes": "Please keep it short",
                  "totalPaise": 1,
                  "status": "PENDING"
                }
                """.formatted(haircutId, facialId, raviId);

        mockMvc.perform(post("/api/public/salons/glamour-studio/bookings").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.salonName").value("Salon glamour-studio"))
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.date").value("2026-12-15"))
                .andExpect(jsonPath("$.time").value("10:00:00"))
                .andExpect(jsonPath("$.startsAt").value("2026-12-15T04:30:00Z"))
                .andExpect(jsonPath("$.endsAt").value("2026-12-15T05:45:00Z"))
                .andExpect(jsonPath("$.stylistName").value("Ravi"))
                .andExpect(jsonPath("$.totalPaise").value(79950))
                .andExpect(jsonPath("$.services", hasSize(2)))
                .andExpect(jsonPath("$.services[0].name").value("Haircut"))
                .andExpect(jsonPath("$.services[1].name").value("Facial"))
                .andExpect(jsonPath("$.manageToken").isNotEmpty());

        Integer itemCount = jdbc.queryForObject("SELECT count(*) FROM booking_item", Integer.class);
        assertThat(itemCount).isEqualTo(2);
        Integer zeroPos = jdbc.queryForObject(
                "SELECT position FROM booking_item WHERE service_name = 'Haircut'", Integer.class);
        Integer onePos = jdbc.queryForObject(
                "SELECT position FROM booking_item WHERE service_name = 'Facial'", Integer.class);
        assertThat(zeroPos).isZero();
        assertThat(onePos).isEqualTo(1);
    }

    @Test
    void bookingWithAutoConfirmOffIsPendingWithExpiry() throws Exception {
        jdbc.update("UPDATE salon SET auto_confirm = false, pending_expiry_min = 120 WHERE id = ?", salonId);

        postBooking(haircutId, raviId, "2026-12-15", "10:00", "Priya", "9876543210")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"));

        Instant expiresAt = jdbc.queryForObject("SELECT expires_at FROM booking", Instant.class);
        assertThat(expiresAt).isEqualTo(clock.instant().plusSeconds(120 * 60L));
    }

    @Test
    void anyStylistGoesToLeastBusyStylist() throws Exception {
        String meeraId = createStaff(owner, "Meera", 1);
        linkServices(owner, meeraId, "[\"" + haircutId + "\"]");
        setHours(owner, meeraId, "{\"blocks\":[{\"dayOfWeek\":2,\"start\":\"10:00\",\"end\":\"19:00\"}]}");

        // Ravi gets booked at 10:00 first (only Ravi chosen).
        postBooking(haircutId, raviId, "2026-12-15", "10:00", "Asha", "9876543211")
                .andExpect(status().isCreated());

        // Now "any stylist" at 11:00 must pick Meera (0 bookings < Ravi's 1 booking).
        postBooking(haircutId, null, "2026-12-15", "11:00", "Neha", "9876543212")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.stylistName").value("Meera"));
    }

    @Test
    void chosenStylistIsNeverSwapped() throws Exception {
        String meeraId = createStaff(owner, "Meera", 1);
        linkServices(owner, meeraId, "[\"" + haircutId + "\"]");
        setHours(owner, meeraId, "{\"blocks\":[{\"dayOfWeek\":2,\"start\":\"10:00\",\"end\":\"19:00\"}]}");

        postBooking(haircutId, raviId, "2026-12-15", "10:00", "Asha", "9876543211")
                .andExpect(status().isCreated());

        // Meera is free at 10:00, but customer chose Ravi -> must get 409 SLOT_TAKEN.
        postBooking(haircutId, raviId, "2026-12-15", "10:00", "Neha", "9876543212")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SLOT_TAKEN"));

        Integer count = jdbc.queryForObject("SELECT count(*) FROM booking", Integer.class);
        assertThat(count).isEqualTo(1);
    }

    @Test
    void storesOnlyTheTokenHash() throws Exception {
        String response = postBooking(haircutId, raviId, "2026-12-15", "10:00", "Priya", "9876543210")
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        String rawToken = JsonPath.read(response, "$.manageToken");
        String storedHash = jdbc.queryForObject("SELECT manage_token_hash FROM booking", String.class);

        assertThat(storedHash).isNotEqualTo(rawToken);
        assertThat(storedHash).isEqualTo(ManageTokens.hash(rawToken));
    }

    @Test
    void bookedTimeDisappearsFromAvailability() throws Exception {
        postBooking(haircutId, raviId, "2026-12-15", "10:00", "Priya", "9876543210")
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/public/salons/glamour-studio/availability")
                        .param("date", "2026-12-15")
                        .param("services", haircutId)
                        .param("staff", raviId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.slots[*].time", not(hasItem("10:00:00"))))
                .andExpect(jsonPath("$.slots[*].time", not(hasItem("10:15:00"))))
                .andExpect(jsonPath("$.slots[*].time", hasItem("10:30:00")));
    }

    @Test
    void overduePendingIsExpiredSoTheSlotCanBeBookedAgain() throws Exception {
        UUID oldCustomer = jdbc.queryForObject(
                "INSERT INTO customer (salon_id, phone, name) VALUES (?, '9000000001', 'Old') RETURNING id",
                UUID.class, salonId);
        UUID oldBookingId = jdbc.queryForObject(
                """
                INSERT INTO booking (salon_id, staff_id, customer_id, starts_at, ends_at, status, source,
                                     total_paise, expires_at)
                VALUES (?, ?, ?, '2026-12-15T04:30:00Z'::timestamptz, '2026-12-15T05:00:00Z'::timestamptz,
                        'PENDING', 'ONLINE', 30000, '2026-12-14T03:00:00Z'::timestamptz)
                RETURNING id
                """,
                UUID.class, salonId, UUID.fromString(raviId), oldCustomer);

        postBooking(haircutId, raviId, "2026-12-15", "10:00", "Priya", "9876543210")
                .andExpect(status().isCreated());

        String oldStatus = jdbc.queryForObject(
                "SELECT status FROM booking WHERE id = ?", String.class, oldBookingId);
        assertThat(oldStatus).isEqualTo("EXPIRED");
    }

    @Test
    void blockedPhoneGets403() throws Exception {
        jdbc.update("INSERT INTO customer (salon_id, phone, name, blocked) VALUES (?, '9876543210', 'Blocked', true)",
                salonId);

        postBooking(haircutId, raviId, "2026-12-15", "10:00", "Blocked", "9876543210")
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("PHONE_BLOCKED"));
    }

    @Test
    void thirdActiveBookingForSamePhoneGets409() throws Exception {
        postBooking(haircutId, raviId, "2026-12-15", "10:00", "Priya", "9876543210")
                .andExpect(status().isCreated());
        postBooking(haircutId, raviId, "2026-12-15", "11:00", "Priya", "9876543210")
                .andExpect(status().isCreated());

        postBooking(haircutId, raviId, "2026-12-15", "12:00", "Priya", "9876543210")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("TOO_MANY_BOOKINGS"));
    }

    @Test
    void timeOutsideWorkingHoursOrInsideNoticeGets409SlotTaken() throws Exception {
        // Outside working hours (08:00 < 10:00)
        postBooking(haircutId, raviId, "2026-12-15", "08:00", "Priya", "9876543210")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SLOT_TAKEN"));

        // Inside notice on Monday 2026-12-14 (now = 09:00 IST, minNotice = 60 min -> 09:30 invalid, even if open)
        setHours(owner, raviId, "{\"blocks\":[{\"dayOfWeek\":1,\"start\":\"09:00\",\"end\":\"19:00\"}]}");
        postBooking(haircutId, raviId, "2026-12-14", "09:30", "Priya", "9876543210")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SLOT_TAKEN"));
    }

    @Test
    void otherSalonServiceGets404() throws Exception {
        Cookie ownerB = testUsers().loginAsNewOwner("other-salon");
        String otherServiceId = createService(ownerB, "Massage", "900", 60);

        postBooking(otherServiceId, null, "2026-12-15", "10:00", "Priya", "9876543210")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void invalidPhoneGets400() throws Exception {
        postBooking(haircutId, raviId, "2026-12-15", "10:00", "Priya", "12345")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    @Test
    void existingCustomerKeepsStoredName() throws Exception {
        postBooking(haircutId, raviId, "2026-12-15", "10:00", "Priya Original", "9876543210")
                .andExpect(status().isCreated());
        postBooking(haircutId, raviId, "2026-12-15", "11:00", "Priya Different", "9876543210")
                .andExpect(status().isCreated());

        Map<String, Object> customer = jdbc.queryForMap(
                "SELECT name FROM customer WHERE salon_id = ? AND phone = '9876543210'", salonId);
        assertThat(customer.get("name")).isEqualTo("Priya Original");
    }

    private ResultActions postBooking(
            String serviceId, String staffId, String date, String time, String name, String phone)
            throws Exception {
        String staffJson = staffId == null ? "null" : "\"" + staffId + "\"";
        String body = """
                {
                  "serviceIds": ["%s"],
                  "staffId": %s,
                  "date": "%s",
                  "time": "%s",
                  "customerName": "%s",
                  "phone": "%s"
                }
                """.formatted(serviceId, staffJson, date, time, name, phone);
        return mockMvc.perform(post("/api/public/salons/glamour-studio/bookings").with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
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

    private void linkServices(Cookie session, String staffId, String serviceIdsJson) throws Exception {
        mockMvc.perform(put("/api/owner/staff/" + staffId + "/services").cookie(session).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(serviceIdsJson))
                .andExpect(status().isOk());
    }

    private void setHours(Cookie session, String staffId, String json) throws Exception {
        mockMvc.perform(put("/api/owner/staff/" + staffId + "/hours").cookie(session).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isOk());
    }
}
