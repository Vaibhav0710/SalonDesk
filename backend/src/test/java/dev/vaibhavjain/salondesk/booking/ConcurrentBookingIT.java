package dev.vaibhavjain.salondesk.booking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import com.jayway.jsonpath.JsonPath;

import dev.vaibhavjain.salondesk.platform.testsupport.PostgresIT;
import jakarta.servlet.http.Cookie;

class ConcurrentBookingIT extends PostgresIT {

    private String haircutId;
    private String raviId;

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
    }

    @Test
    void twoCustomersSameSlotAtSameMomentOneWins() throws Exception {
        for (int attempt = 0; attempt < 5; attempt++) {
            jdbc.update("DELETE FROM booking");

            CountDownLatch ready = new CountDownLatch(2);
            CountDownLatch start = new CountDownLatch(1);
            try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
                Future<MvcResult> first = pool.submit(bookTask(ready, start, "Customer One", "9876543210"));
                Future<MvcResult> second = pool.submit(bookTask(ready, start, "Customer Two", "9876543211"));

                ready.await();
                start.countDown();

                MvcResult r1 = first.get();
                MvcResult r2 = second.get();

                List<Integer> statuses = List.of(r1.getResponse().getStatus(), r2.getResponse().getStatus());
                assertThat(statuses).containsExactlyInAnyOrder(201, 409);

                MvcResult conflict = r1.getResponse().getStatus() == 409 ? r1 : r2;
                String code = JsonPath.read(conflict.getResponse().getContentAsString(), "$.code");
                assertThat(code).isEqualTo("SLOT_TAKEN");

                Integer bookingCount = jdbc.queryForObject("SELECT count(*) FROM booking", Integer.class);
                assertThat(bookingCount).isEqualTo(1);
            }
        }
    }

    private Callable<MvcResult> bookTask(CountDownLatch ready, CountDownLatch start, String name, String phone) {
        return () -> {
            String body = """
                    {
                      "serviceIds": ["%s"],
                      "staffId": "%s",
                      "date": "2026-12-15",
                      "time": "10:00",
                      "customerName": "%s",
                      "phone": "%s"
                    }
                    """.formatted(haircutId, raviId, name, phone);
            ready.countDown();
            start.await();
            return mockMvc.perform(post("/api/public/salons/glamour-studio/bookings").with(csrf())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andReturn();
        };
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
