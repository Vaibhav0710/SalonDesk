package dev.vaibhavjain.salondesk.salon;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import dev.vaibhavjain.salondesk.salon.dto.CreateSalonRequest;
import dev.vaibhavjain.salondesk.salon.dto.SalonCreatedResponse;
import jakarta.validation.Valid;

/** Platform admin only (enforced in SecurityConfig for /api/admin/**). */
@RestController
@RequestMapping("/api/admin/salons")
public class AdminSalonController {

    private final SalonSetupService salonSetup;

    public AdminSalonController(SalonSetupService salonSetup) {
        this.salonSetup = salonSetup;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SalonCreatedResponse create(@Valid @RequestBody CreateSalonRequest request) {
        return salonSetup.createSalon(request);
    }
}
