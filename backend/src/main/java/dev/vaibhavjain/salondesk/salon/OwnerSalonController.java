package dev.vaibhavjain.salondesk.salon;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import dev.vaibhavjain.salondesk.platform.tenant.TenantContext;
import dev.vaibhavjain.salondesk.salon.dto.SalonSettings;
import jakarta.validation.Valid;

/** Owner only (enforced in SecurityConfig for /api/owner/**). Salon id comes from the session. */
@RestController
@RequestMapping("/api/owner/salon")
public class OwnerSalonController {

    private final SalonSettingsService settings;
    private final TenantContext tenant;

    public OwnerSalonController(SalonSettingsService settings, TenantContext tenant) {
        this.settings = settings;
        this.tenant = tenant;
    }

    @GetMapping
    public SalonSettings get() {
        return settings.get(tenant.salonId());
    }

    @PutMapping
    public SalonSettings update(@Valid @RequestBody SalonSettings body) {
        return settings.update(tenant.salonId(), body);
    }
}
