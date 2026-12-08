package dev.vaibhavjain.salondesk.catalog;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import dev.vaibhavjain.salondesk.catalog.dto.ServiceRequest;
import dev.vaibhavjain.salondesk.catalog.dto.ServiceResponse;
import dev.vaibhavjain.salondesk.platform.tenant.TenantContext;
import jakarta.validation.Valid;

/** Owner only (enforced in SecurityConfig for /api/owner/**). Salon id comes from the session. */
@RestController
@RequestMapping("/api/owner/services")
public class OwnerCatalogController {

    private final CatalogService catalog;
    private final TenantContext tenant;

    public OwnerCatalogController(CatalogService catalog, TenantContext tenant) {
        this.catalog = catalog;
        this.tenant = tenant;
    }

    @GetMapping
    public List<ServiceResponse> list() {
        return catalog.list(tenant.salonId());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ServiceResponse create(@Valid @RequestBody ServiceRequest body) {
        return catalog.create(tenant.salonId(), body);
    }

    @GetMapping("/{id}")
    public ServiceResponse get(@PathVariable UUID id) {
        return catalog.get(tenant.salonId(), id);
    }

    @PutMapping("/{id}")
    public ServiceResponse update(@PathVariable UUID id, @Valid @RequestBody ServiceRequest body) {
        return catalog.update(tenant.salonId(), id, body);
    }

    @PostMapping("/{id}/deactivate")
    public ServiceResponse deactivate(@PathVariable UUID id) {
        return catalog.deactivate(tenant.salonId(), id);
    }

    @PostMapping("/{id}/activate")
    public ServiceResponse activate(@PathVariable UUID id) {
        return catalog.activate(tenant.salonId(), id);
    }
}
