package dev.vaibhavjain.salondesk.catalog;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;

import dev.vaibhavjain.salondesk.platform.testsupport.PostgresIT;
import jakarta.servlet.http.Cookie;

class OwnerCatalogIT extends PostgresIT {

    private Cookie ownerA;
    private Cookie ownerB;

    @BeforeEach
    void setUp() throws Exception {
        resetDatabase();
        ownerA = testUsers().loginAsNewOwner("salon-a");
        ownerB = testUsers().loginAsNewOwner("salon-b");
    }

    @Test
    void ownerCreatesServiceAndPriceIsStoredInPaise() throws Exception {
        createService(ownerA, serviceJson("Haircut", "Hair", "499.50", 30))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.name").value("Haircut"))
                .andExpect(jsonPath("$.category").value("Hair"))
                .andExpect(jsonPath("$.pricePaise").value(49950))
                .andExpect(jsonPath("$.durationMin").value(30))
                .andExpect(jsonPath("$.active").value(true));
    }

    @Test
    void listShowsOnlyOwnSalonServicesOrderedActiveFirstThenByName() throws Exception {
        String idBeard = createAndReturnId(ownerA, serviceJson("Beard Trim", "Grooming", "200", 15));
        createService(ownerA, serviceJson("Alpha Facial", "Skin", "800", 45)).andExpect(status().isCreated());
        createService(ownerA, serviceJson("Haircut", "Hair", "400", 30)).andExpect(status().isCreated());
        createService(ownerB, serviceJson("Salon B Only", "Hair", "500", 30)).andExpect(status().isCreated());

        mockMvc.perform(post("/api/owner/services/" + idBeard + "/deactivate").cookie(ownerA).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));

        mockMvc.perform(get("/api/owner/services").cookie(ownerA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[*].name", contains("Alpha Facial", "Haircut", "Beard Trim")));
    }

    @Test
    void ownerUpdatesDeactivatesAndActivatesService() throws Exception {
        String id = createAndReturnId(ownerA, serviceJson("Haircut", "Hair", "400", 30));

        mockMvc.perform(get("/api/owner/services/" + id).cookie(ownerA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Haircut"));

        mockMvc.perform(put("/api/owner/services/" + id).cookie(ownerA).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(serviceJson("Senior Haircut", "Styling", "650.00", 45)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Senior Haircut"))
                .andExpect(jsonPath("$.pricePaise").value(65000))
                .andExpect(jsonPath("$.durationMin").value(45));

        mockMvc.perform(post("/api/owner/services/" + id + "/deactivate").cookie(ownerA).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));

        mockMvc.perform(post("/api/owner/services/" + id + "/activate").cookie(ownerA).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(true));
    }

    @Test
    void otherSalonOwnerGets404OnGetUpdateDeactivateAndActivate() throws Exception {
        String id = createAndReturnId(ownerA, serviceJson("Haircut", "Hair", "400", 30));

        mockMvc.perform(get("/api/owner/services/" + id).cookie(ownerB))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
        mockMvc.perform(put("/api/owner/services/" + id).cookie(ownerB).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(serviceJson("Hacked", "Hair", "100", 15)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
        mockMvc.perform(post("/api/owner/services/" + id + "/deactivate").cookie(ownerB).with(csrf()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
        mockMvc.perform(post("/api/owner/services/" + id + "/activate").cookie(ownerB).with(csrf()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void durationNotMultipleOf5Returns400() throws Exception {
        createService(ownerA, serviceJson("Haircut", "Hair", "400", 17))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_DURATION"));
    }

    @Test
    void negativePriceAndMoreThanTwoDecimalsReturn400() throws Exception {
        createService(ownerA, serviceJson("Haircut", "Hair", "-10", 30))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));

        createService(ownerA, serviceJson("Haircut", "Hair", "99.999", 30))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PRICE"));
    }

    @Test
    void staffUserGets403OnAllServiceEndpoints() throws Exception {
        String id = createAndReturnId(ownerA, serviceJson("Haircut", "Hair", "400", 30));
        Cookie staff = testUsers().loginAsNewStaff("salon-a", "staff@salon-a.test");

        mockMvc.perform(get("/api/owner/services").cookie(staff))
                .andExpect(status().isForbidden());
        createService(staff, serviceJson("Hack", null, "100", 15))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/owner/services/" + id).cookie(staff))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/owner/services/" + id).cookie(staff).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(serviceJson("Hack", null, "100", 15)))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/owner/services/" + id + "/deactivate").cookie(staff).with(csrf()))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/owner/services/" + id + "/activate").cookie(staff).with(csrf()))
                .andExpect(status().isForbidden());
    }

    private ResultActions createService(Cookie session, String json) throws Exception {
        return mockMvc.perform(post("/api/owner/services").cookie(session).with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json));
    }

    private String createAndReturnId(Cookie session, String json) throws Exception {
        String body = createService(session, json)
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.id");
    }

    private static String serviceJson(String name, String category, String priceRupees, int durationMin) {
        String cat = category == null ? "null" : "\"" + category + "\"";
        return """
                {
                  "name": "%s",
                  "category": %s,
                  "priceRupees": %s,
                  "durationMin": %d
                }
                """.formatted(name, cat, priceRupees, durationMin);
    }
}
