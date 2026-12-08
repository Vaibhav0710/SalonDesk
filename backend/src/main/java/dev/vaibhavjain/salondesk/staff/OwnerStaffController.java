package dev.vaibhavjain.salondesk.staff;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import dev.vaibhavjain.salondesk.platform.tenant.TenantContext;
import dev.vaibhavjain.salondesk.staff.dto.StaffLoginRequest;
import dev.vaibhavjain.salondesk.staff.dto.StaffLoginResponse;
import dev.vaibhavjain.salondesk.staff.dto.StaffRequest;
import dev.vaibhavjain.salondesk.staff.dto.StaffResponse;
import dev.vaibhavjain.salondesk.staff.dto.TimeOffRequest;
import dev.vaibhavjain.salondesk.staff.dto.TimeOffResponse;
import dev.vaibhavjain.salondesk.staff.dto.WeeklyHoursRequest;
import jakarta.validation.Valid;

/** Owner only (enforced in SecurityConfig for /api/owner/**). Salon id comes from the session. */
@RestController
@RequestMapping("/api/owner/staff")
public class OwnerStaffController {

    private final StaffService staffService;
    private final TenantContext tenant;

    public OwnerStaffController(StaffService staffService, TenantContext tenant) {
        this.staffService = staffService;
        this.tenant = tenant;
    }

    @GetMapping
    public List<StaffResponse> list() {
        return staffService.list(tenant.salonId());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public StaffResponse create(@Valid @RequestBody StaffRequest body) {
        return staffService.create(tenant.salonId(), body);
    }

    @GetMapping("/{id}")
    public StaffResponse get(@PathVariable UUID id) {
        return staffService.get(tenant.salonId(), id);
    }

    @PutMapping("/{id}")
    public StaffResponse update(@PathVariable UUID id, @Valid @RequestBody StaffRequest body) {
        return staffService.update(tenant.salonId(), id, body);
    }

    @PutMapping("/{id}/services")
    public StaffResponse setServices(@PathVariable UUID id, @RequestBody List<UUID> serviceIds) {
        return staffService.setServices(tenant.salonId(), id, serviceIds);
    }

    @PutMapping("/{id}/hours")
    public StaffResponse setHours(@PathVariable UUID id, @Valid @RequestBody WeeklyHoursRequest body) {
        return staffService.setHours(tenant.salonId(), id, body);
    }

    @GetMapping("/{id}/time-off")
    public List<TimeOffResponse> listTimeOff(@PathVariable UUID id) {
        return staffService.listTimeOff(tenant.salonId(), id);
    }

    @PostMapping("/{id}/time-off")
    @ResponseStatus(HttpStatus.CREATED)
    public TimeOffResponse addTimeOff(@PathVariable UUID id, @Valid @RequestBody TimeOffRequest body) {
        return staffService.addTimeOff(tenant.salonId(), id, body);
    }

    @DeleteMapping("/{id}/time-off/{timeOffId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteTimeOff(@PathVariable UUID id, @PathVariable UUID timeOffId) {
        staffService.deleteTimeOff(tenant.salonId(), id, timeOffId);
    }

    @PostMapping("/{id}/login")
    @ResponseStatus(HttpStatus.CREATED)
    public StaffLoginResponse createLogin(@PathVariable UUID id, @Valid @RequestBody StaffLoginRequest body) {
        return staffService.createLogin(tenant.salonId(), id, body);
    }
}
