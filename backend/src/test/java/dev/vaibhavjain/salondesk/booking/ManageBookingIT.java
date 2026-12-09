package dev.vaibhavjain.salondesk.booking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import com.jayway.jsonpath.JsonPath;

import dev.vaibhavjain.salondesk.platform.testsupport.PostgresIT;
import jakarta.servlet.http.Cookie;

class ManageBookingIT extends PostgresIT {

    private String haircutId;
    private String raviId;
    private String manageToken;

    @BeforeEach
    void setUp() throws Exception {
        resetDatabase();
        Cookie owner = testUsers().loginAsNewOwner("glamour-studio");
        haircutId = createService(owner, "Haircut", "400", 30);
        raviId = createStaff(owner, "Ravi", 0);

        mockMvc.perform(put("/api/owner/staff/" + raviId + "/services").cookie(owner).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("[\"" + haircutId + "\"]"))
                .andExpect(status().isOk());
        mockMvc.perform(put("/api/owner/staff/" + raviId + "/hours").cookie(owner).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"blocks\":[{\"dayOfWeek\":2,\"start\":\"10:00\",\"end\":\"19:00\"}]}"))
                .andExpect(status().isOk());

        manageToken = book("2026-12-15", "10:00", "Priya Sharma", "9811122233");
    }

    @Test
    void viewShowsBookingByToken() throws Exception {
        mockMvc.perform(get("/api/public/bookings/" + manageToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.salonName").value("Salon glamour-studio"))
                .andExpect(jsonPath("$.salonPhone").value("9876543210"))
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.date").value("2026-12-15"))
                .andExpect(jsonPath("$.time").value("10:00:00"))
                .andExpect(jsonPath("$.startsAt").value("2026-12-15T04:30:00Z"))
                .andExpect(jsonPath("$.endsAt").value("2026-12-15T05:00:00Z"))
                .andExpect(jsonPath("$.stylistName").value("Ravi"))
                .andExpect(jsonPath("$.services", hasSize(1)))
                .andExpect(jsonPath("$.services[0].name").value("Haircut"))
                .andExpect(jsonPath("$.totalPaise").value(40000))
                .andExpect(jsonPath("$.canCancel").value(true));
    }

    @Test
    void unknownTokenReturns404() throws Exception {
        mockMvc.perform(get("/api/public/bookings/not-a-real-token"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void customerCancelsAndSlotIsFreeAgain() throws Exception {
        mockMvc.perform(post("/api/public/bookings/" + manageToken + "/cancel").with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.canCancel").value(false));

        mockMvc.perform(get("/api/public/salons/glamour-studio/availability")
                        .param("date", "2026-12-15")
                        .param("services", haircutId)
                        .param("staff", raviId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.slots[*].time", hasItem("10:00:00")));
    }

    @Test
    void cancelInsideMinimumNoticeGets409TooLate() throws Exception {
        // Booking starts 2026-12-15T04:30:00Z (10:00 IST); minNotice = 60 min -> inside notice at 09:30 IST.
        clock.setInstant(Instant.parse("2026-12-15T04:00:00Z"));

        mockMvc.perform(get("/api/public/bookings/" + manageToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.canCancel").value(false));

        mockMvc.perform(post("/api/public/bookings/" + manageToken + "/cancel").with(csrf()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("TOO_LATE_TO_CANCEL"));
    }

    @Test
    void cancelTwiceGets409NotCancellable() throws Exception {
        mockMvc.perform(post("/api/public/bookings/" + manageToken + "/cancel").with(csrf()))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/public/bookings/" + manageToken + "/cancel").with(csrf()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("NOT_CANCELLABLE"));
    }

    @Test
    void viewNeverShowsCustomerPhoneOrOtherBookings() throws Exception {
        book("2026-12-15", "11:00", "Other Customer", "9988776655");

        String body = mockMvc.perform(get("/api/public/bookings/" + manageToken))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(body).doesNotContain("Priya Sharma");
        assertThat(body).doesNotContain("9811122233");
        assertThat(body).doesNotContain("Other Customer");
        assertThat(body).doesNotContain("9988776655");
    }

    private String book(String date, String time, String name, String phone) throws Exception {
        String body = """
                {
                  "serviceIds": ["%s"],
                  "staffId": "%s",
                  "date": "%s",
                  "time": "%s",
                  "customerName": "%s",
                  "phone": "%s"
                }
                """.formatted(haircutId, raviId, date, time, name, phone);
        String res = mockMvc.perform(post("/api/public/salons/glamour-studio/bookings").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(res, "$.manageToken");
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
}
