package dev.vaibhavjain.salondesk.platform.error;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import dev.vaibhavjain.salondesk.platform.testsupport.PostgresIT;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;

@Import(GlobalExceptionHandlerIT.ErrorTestController.class)
class GlobalExceptionHandlerIT extends PostgresIT {

    @Test
    void notFoundExceptionBecomes404WithCode() throws Exception {
        mockMvc.perform(get("/test/not-found"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("Booking not found."));
    }

    @Test
    void conflictExceptionBecomes409WithItsOwnCode() throws Exception {
        mockMvc.perform(get("/test/conflict"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SLOT_TAKEN"))
                .andExpect(jsonPath("$.message").value("That time was just booked."));
    }

    @Test
    void unexpectedErrorBecomes500WithoutDetails() throws Exception {
        mockMvc.perform(get("/test/crash"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
                .andExpect(jsonPath("$.message").value("Something went wrong."))
                .andExpect(content().string(not(containsString("password"))));
    }

    @Test
    void invalidBodyBecomes400WithFieldNames() throws Exception {
        mockMvc.perform(post("/test/validate").contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.message").value(containsString("name")));
    }

    @Test
    void unreadableBodyBecomes400() throws Exception {
        mockMvc.perform(post("/test/validate").contentType(MediaType.APPLICATION_JSON).content("{not json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));
    }

    @Test
    void unknownPathStays404() throws Exception {
        mockMvc.perform(get("/test/no-such-path"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    /** Only exists in this test: throws each kind of error on purpose. */
    @RestController
    static class ErrorTestController {

        record NameRequest(@NotBlank String name) {}

        @GetMapping("/test/not-found")
        void notFound() {
            throw new NotFoundException("Booking");
        }

        @GetMapping("/test/conflict")
        void conflict() {
            throw new ConflictException("SLOT_TAKEN", "That time was just booked.");
        }

        @GetMapping("/test/crash")
        void crash() {
            throw new IllegalStateException("db password=secret");
        }

        @PostMapping("/test/validate")
        void validate(@Valid @RequestBody NameRequest request) {
            // Reaching here means the body was valid.
        }
    }
}
