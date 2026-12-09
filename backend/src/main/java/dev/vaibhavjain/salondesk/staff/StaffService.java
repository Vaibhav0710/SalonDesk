package dev.vaibhavjain.salondesk.staff;

import java.time.Instant;
import java.time.ZoneId;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dev.vaibhavjain.salondesk.catalog.CatalogService;
import dev.vaibhavjain.salondesk.catalog.ServiceItem;
import dev.vaibhavjain.salondesk.catalog.dto.ServiceResponse;
import dev.vaibhavjain.salondesk.platform.auth.AccountService;
import dev.vaibhavjain.salondesk.platform.auth.AccountService.NewAccount;
import dev.vaibhavjain.salondesk.platform.error.ApiException;
import dev.vaibhavjain.salondesk.platform.error.ConflictException;
import dev.vaibhavjain.salondesk.platform.error.NotFoundException;
import dev.vaibhavjain.salondesk.platform.tenant.SalonMember;
import dev.vaibhavjain.salondesk.platform.tenant.SalonMemberRepository;
import dev.vaibhavjain.salondesk.salon.SalonSettingsService;
import dev.vaibhavjain.salondesk.staff.dto.HoursBlock;
import dev.vaibhavjain.salondesk.staff.dto.PublicStylist;
import dev.vaibhavjain.salondesk.staff.dto.StaffCandidate;
import dev.vaibhavjain.salondesk.staff.dto.StaffLoginRequest;
import dev.vaibhavjain.salondesk.staff.dto.StaffLoginResponse;
import dev.vaibhavjain.salondesk.staff.dto.StaffRequest;
import dev.vaibhavjain.salondesk.staff.dto.StaffResponse;
import dev.vaibhavjain.salondesk.staff.dto.TimeOffRequest;
import dev.vaibhavjain.salondesk.staff.dto.TimeOffResponse;
import dev.vaibhavjain.salondesk.staff.dto.WeeklyHoursRequest;

/** Manages stylists, their offered services, weekly hours, time off and staff logins (FR4, FR5). */
@Service
public class StaffService {

    private static final Logger log = LoggerFactory.getLogger(StaffService.class);

    private final StaffRepository staffRepo;
    private final StaffServiceLinkRepository staffServices;
    private final WorkingHoursRepository workingHours;
    private final TimeOffRepository timeOffs;
    private final SalonMemberRepository members;
    private final CatalogService catalog;
    private final SalonSettingsService salonSettings;
    private final AccountService accounts;
    private final ScheduleValidator scheduleValidator = new ScheduleValidator();

    public StaffService(StaffRepository staffRepo, StaffServiceLinkRepository staffServices,
            WorkingHoursRepository workingHours, TimeOffRepository timeOffs, SalonMemberRepository members,
            CatalogService catalog, SalonSettingsService salonSettings, AccountService accounts) {
        this.staffRepo = staffRepo;
        this.staffServices = staffServices;
        this.workingHours = workingHours;
        this.timeOffs = timeOffs;
        this.members = members;
        this.catalog = catalog;
        this.salonSettings = salonSettings;
        this.accounts = accounts;
    }

    @Transactional(readOnly = true)
    public List<StaffResponse> list(UUID salonId) {
        List<Staff> list = staffRepo.findBySalonIdOrderByDisplayOrderAscNameAsc(salonId);
        if (list.isEmpty()) {
            return List.of();
        }
        List<UUID> staffIds = list.stream().map(Staff::getId).toList();
        Map<UUID, List<UUID>> servicesByStaff = staffServices.findByStaffIdIn(staffIds).stream()
                .collect(Collectors.groupingBy(
                        StaffServiceLink::getStaffId,
                        Collectors.mapping(StaffServiceLink::getServiceId, Collectors.toList())));
        Map<UUID, List<HoursBlock>> hoursByStaff = workingHours
                .findByStaffIdInOrderByDayOfWeekAscStartTimeAsc(staffIds).stream()
                .collect(Collectors.groupingBy(
                        WorkingHours::getStaffId,
                        Collectors.mapping(StaffService::toHoursBlock, Collectors.toList())));
        Set<UUID> withLogin = members.findBySalonIdAndStaffIdIsNotNull(salonId).stream()
                .map(SalonMember::getStaffId)
                .collect(Collectors.toSet());

        return list.stream()
                .map(s -> new StaffResponse(
                        s.getId(),
                        s.getName(),
                        s.getPhone(),
                        s.isActive(),
                        s.getDisplayOrder(),
                        servicesByStaff.getOrDefault(s.getId(), List.of()),
                        hoursByStaff.getOrDefault(s.getId(), List.of()),
                        withLogin.contains(s.getId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public StaffResponse get(UUID salonId, UUID staffId) {
        return toResponse(loadOwned(salonId, staffId));
    }

    @Transactional
    public StaffResponse create(UUID salonId, StaffRequest request) {
        boolean active = request.active() == null || request.active();
        int displayOrder = request.displayOrder() == null ? 0 : request.displayOrder();
        Staff saved = staffRepo.save(Staff.create(
                salonId, request.name().trim(), blankToNull(request.phone()), active, displayOrder));
        log.info("Created staff {} in salon {}", saved.getId(), salonId);
        return toResponse(saved);
    }

    @Transactional
    public StaffResponse update(UUID salonId, UUID staffId, StaffRequest request) {
        Staff staff = loadOwned(salonId, staffId);
        boolean active = request.active() == null ? staff.isActive() : request.active();
        int displayOrder = request.displayOrder() == null ? staff.getDisplayOrder() : request.displayOrder();
        staff.update(request.name().trim(), blankToNull(request.phone()), active, displayOrder);
        log.info("Updated staff {} in salon {}", staffId, salonId);
        return toResponse(staff);
    }

    @Transactional
    public StaffResponse setServices(UUID salonId, UUID staffId, Collection<UUID> serviceIds) {
        Staff staff = loadOwned(salonId, staffId);
        List<ServiceItem> activeServices = catalog.findActiveForSalon(salonId, serviceIds);
        staffServices.deleteByStaffId(staffId);
        staffServices.flush();
        List<StaffServiceLink> links = activeServices.stream()
                .map(service -> new StaffServiceLink(staffId, service.getId()))
                .toList();
        staffServices.saveAll(links);
        log.info("Updated {} services for staff {} in salon {}", links.size(), staffId, salonId);
        return toResponse(staff);
    }

    @Transactional
    public StaffResponse setHours(UUID salonId, UUID staffId, WeeklyHoursRequest request) {
        Staff staff = loadOwned(salonId, staffId);
        scheduleValidator.validate(request.blocks());
        workingHours.deleteByStaffId(staffId);
        workingHours.flush();
        List<WorkingHours> rows = request.blocks().stream()
                .map(b -> WorkingHours.of(staffId, b.dayOfWeek(), b.start(), b.end()))
                .toList();
        workingHours.saveAll(rows);
        log.info("Updated {} working-hour blocks for staff {} in salon {}", rows.size(), staffId, salonId);
        return toResponse(staff);
    }

    @Transactional(readOnly = true)
    public List<TimeOffResponse> listTimeOff(UUID salonId, UUID staffId) {
        loadOwned(salonId, staffId);
        return timeOffs.findByStaffIdOrderByStartsAtAsc(staffId).stream()
                .map(StaffService::toTimeOffResponse)
                .toList();
    }

    @Transactional
    public TimeOffResponse addTimeOff(UUID salonId, UUID staffId, TimeOffRequest request) {
        loadOwned(salonId, staffId);
        if (!request.endsAt().isAfter(request.startsAt())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "TIME_OFF_INVALID",
                    "Time off end must be after start.");
        }
        ZoneId zone = salonSettings.timezone(salonId);
        Instant startsAt = request.startsAt().atZone(zone).toInstant();
        Instant endsAt = request.endsAt().atZone(zone).toInstant();
        TimeOff saved = timeOffs.save(TimeOff.create(staffId, startsAt, endsAt, blankToNull(request.reason())));
        log.info("Added time off {} for staff {} in salon {}", saved.getId(), staffId, salonId);
        return toTimeOffResponse(saved);
    }

    @Transactional
    public void deleteTimeOff(UUID salonId, UUID staffId, UUID timeOffId) {
        loadOwned(salonId, staffId);
        TimeOff off = timeOffs.findByIdAndStaffId(timeOffId, staffId)
                .orElseThrow(() -> new NotFoundException("TimeOff"));
        timeOffs.delete(off);
        log.info("Deleted time off {} for staff {} in salon {}", timeOffId, staffId, salonId);
    }

    @Transactional
    public StaffLoginResponse createLogin(UUID salonId, UUID staffId, StaffLoginRequest request) {
        Staff staff = loadOwned(salonId, staffId);
        if (members.existsByStaffId(staffId)) {
            throw new ConflictException("STAFF_HAS_LOGIN", "This staff member already has a login.");
        }
        NewAccount account = accounts.createWithTemporaryPassword(request.email(), staff.getName());
        members.save(SalonMember.staff(salonId, account.userId(), staffId));
        log.info("Created login user {} for staff {} in salon {}", account.userId(), staffId, salonId);
        return new StaffLoginResponse(account.email(), account.temporaryPassword());
    }

    /** Active stylists for the public booking page, with only active service ids linked. */
    @Transactional(readOnly = true)
    public List<PublicStylist> activeStylistsForBooking(UUID salonId) {
        List<Staff> activeStaff = staffRepo.findBySalonIdAndActiveTrueOrderByDisplayOrderAscNameAsc(salonId);
        if (activeStaff.isEmpty()) {
            return List.of();
        }
        Set<UUID> activeServiceIds = catalog.listActive(salonId).stream()
                .map(ServiceResponse::id)
                .collect(Collectors.toSet());
        List<UUID> staffIds = activeStaff.stream().map(Staff::getId).toList();
        Map<UUID, List<UUID>> servicesByStaff = staffServices.findByStaffIdIn(staffIds).stream()
                .filter(link -> activeServiceIds.contains(link.getServiceId()))
                .collect(Collectors.groupingBy(
                        StaffServiceLink::getStaffId,
                        Collectors.mapping(StaffServiceLink::getServiceId, Collectors.toList())));
        return activeStaff.stream()
                .map(s -> new PublicStylist(
                        s.getId(),
                        s.getName(),
                        servicesByStaff.getOrDefault(s.getId(), List.of())))
                .toList();
    }

    /** Weekly working-hour blocks for availability calculation (week 2). */
    @Transactional(readOnly = true)
    public List<HoursBlock> weeklyHours(UUID staffId) {
        return workingHours.findByStaffIdOrderByDayOfWeekAscStartTimeAsc(staffId).stream()
                .map(StaffService::toHoursBlock)
                .toList();
    }

    /** Time-off entries overlapping {@code [from, to)} for availability calculation (week 2). */
    @Transactional(readOnly = true)
    public List<TimeOff> timeOff(UUID staffId, Instant from, Instant to) {
        return timeOffs.findByStaffIdAndEndsAtAfterAndStartsAtBeforeOrderByStartsAtAsc(staffId, from, to);
    }

    /** Whether this stylist can perform every requested service (week 2). */
    @Transactional(readOnly = true)
    public boolean canDoAll(UUID staffId, Collection<UUID> serviceIds) {
        if (serviceIds == null || serviceIds.isEmpty()) {
            return true;
        }
        if (serviceIds.stream().anyMatch(Objects::isNull)) {
            return false;
        }
        Set<UUID> distinct = Set.copyOf(serviceIds);
        return staffServices.countByStaffIdAndServiceIdIn(staffId, distinct) == distinct.size();
    }

    /** Loads one active stylist in {@code salonId}, or throws 404 if missing, inactive, or another salon's. */
    @Transactional(readOnly = true)
    public StaffCandidate activeCandidate(UUID salonId, UUID staffId) {
        Staff staff = staffRepo.findByIdAndSalonIdAndActiveTrue(staffId, salonId)
                .orElseThrow(() -> new NotFoundException("Staff"));
        return new StaffCandidate(staff.getId(), staff.getName(), staff.getDisplayOrder());
    }

    /**
     * Locks an active stylist's row until the surrounding transaction ends, so two bookings for the
     * same stylist are checked and saved one after the other instead of racing.
     */
    @Transactional
    public void lockForBooking(UUID salonId, UUID staffId) {
        staffRepo.lockActive(staffId, salonId).orElseThrow(() -> new NotFoundException("Staff"));
    }

    /** Returns a stylist's display name (even if later deactivated) for existing booking views. */
    @Transactional(readOnly = true)
    public String stylistName(UUID salonId, UUID staffId) {
        return loadOwned(salonId, staffId).getName();
    }

    /** Active stylists in {@code salonId} who can do every service in {@code serviceIds}, ordered by display order. */
    @Transactional(readOnly = true)
    public List<StaffCandidate> qualifiedStylists(UUID salonId, Collection<UUID> serviceIds) {
        if (serviceIds == null || serviceIds.isEmpty() || serviceIds.stream().anyMatch(Objects::isNull)) {
            return List.of();
        }
        Set<UUID> distinct = Set.copyOf(serviceIds);
        return staffRepo.findQualifiedActive(salonId, distinct, distinct.size()).stream()
                .map(s -> new StaffCandidate(s.getId(), s.getName(), s.getDisplayOrder()))
                .toList();
    }

    /** Batch weekly working-hour blocks for one day of week (1=Mon..7=Sun) across all candidate stylists. */
    @Transactional(readOnly = true)
    public Map<UUID, List<HoursBlock>> weeklyHoursForAll(Collection<UUID> staffIds, int dayOfWeek) {
        if (staffIds == null || staffIds.isEmpty()) {
            return Map.of();
        }
        return workingHours.findByStaffIdInAndDayOfWeekOrderByStartTimeAsc(staffIds, dayOfWeek).stream()
                .collect(Collectors.groupingBy(
                        WorkingHours::getStaffId,
                        Collectors.mapping(StaffService::toHoursBlock, Collectors.toList())));
    }

    /** Batch time-off entries overlapping {@code [from, to)} across all candidate stylists. */
    @Transactional(readOnly = true)
    public Map<UUID, List<TimeOff>> timeOffForAll(Collection<UUID> staffIds, Instant from, Instant to) {
        if (staffIds == null || staffIds.isEmpty()) {
            return Map.of();
        }
        return timeOffs.findByStaffIdInAndEndsAtAfterAndStartsAtBeforeOrderByStartsAtAsc(staffIds, from, to).stream()
                .collect(Collectors.groupingBy(TimeOff::getStaffId));
    }

    private Staff loadOwned(UUID salonId, UUID staffId) {
        return staffRepo.findByIdAndSalonId(staffId, salonId)
                .orElseThrow(() -> new NotFoundException("Staff"));
    }

    private StaffResponse toResponse(Staff staff) {
        UUID staffId = staff.getId();
        List<UUID> serviceIds = staffServices.findByStaffId(staffId).stream()
                .map(StaffServiceLink::getServiceId)
                .toList();
        List<HoursBlock> hours = weeklyHours(staffId);
        boolean hasLogin = members.existsByStaffId(staffId);
        return new StaffResponse(
                staffId,
                staff.getName(),
                staff.getPhone(),
                staff.isActive(),
                staff.getDisplayOrder(),
                serviceIds,
                hours,
                hasLogin);
    }

    private static HoursBlock toHoursBlock(WorkingHours row) {
        return new HoursBlock(row.getDayOfWeek(), row.getStartTime(), row.getEndTime());
    }

    private static TimeOffResponse toTimeOffResponse(TimeOff off) {
        return new TimeOffResponse(off.getId(), off.getStartsAt(), off.getEndsAt(), off.getReason());
    }

    private static String blankToNull(String text) {
        return text == null || text.isBlank() ? null : text.trim();
    }
}
