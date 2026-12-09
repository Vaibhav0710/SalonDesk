package dev.vaibhavjain.salondesk.availability;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dev.vaibhavjain.salondesk.availability.SlotCalculator.TimeRange;
import dev.vaibhavjain.salondesk.availability.dto.AvailabilityResponse;
import dev.vaibhavjain.salondesk.availability.dto.FreeSlot;
import dev.vaibhavjain.salondesk.booking.BusyTimeService;
import dev.vaibhavjain.salondesk.booking.BusyTimeService.BusyInterval;
import dev.vaibhavjain.salondesk.catalog.CatalogService;
import dev.vaibhavjain.salondesk.catalog.ServiceItem;
import dev.vaibhavjain.salondesk.platform.error.ApiException;
import dev.vaibhavjain.salondesk.salon.SalonSettingsService;
import dev.vaibhavjain.salondesk.salon.dto.SalonBookingConfig;
import dev.vaibhavjain.salondesk.staff.StaffService;
import dev.vaibhavjain.salondesk.staff.TimeOff;
import dev.vaibhavjain.salondesk.staff.dto.HoursBlock;
import dev.vaibhavjain.salondesk.staff.dto.StaffCandidate;

/** Computes free start times for online booking from working hours, time off and active bookings (FR7). */
@Service
public class AvailabilityService {

    private static final int MAX_SERVICES_PER_BOOKING = 5;

    private final SalonSettingsService salonSettings;
    private final CatalogService catalog;
    private final StaffService staffService;
    private final BusyTimeService busyTimeService;
    private final Clock clock;
    private final SlotCalculator calculator = new SlotCalculator();

    public AvailabilityService(
            SalonSettingsService salonSettings,
            CatalogService catalog,
            StaffService staffService,
            BusyTimeService busyTimeService,
            Clock clock) {
        this.salonSettings = salonSettings;
        this.catalog = catalog;
        this.staffService = staffService;
        this.busyTimeService = busyTimeService;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public AvailabilityResponse freeSlots(
            UUID salonId, LocalDate date, List<UUID> serviceIds, UUID staffIdOrNull) {
        if (serviceIds == null || serviceIds.isEmpty() || serviceIds.size() > MAX_SERVICES_PER_BOOKING) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_SERVICES",
                    "Choose between 1 and 5 services.");
        }
        if (new HashSet<>(serviceIds).size() != serviceIds.size()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_SERVICES",
                    "Each service can be chosen only once.");
        }
        SalonBookingConfig config = salonSettings.bookingConfig(salonId);
        List<ServiceItem> items = catalog.findActiveForSalon(salonId, serviceIds);
        int durationMin = totalDuration(serviceIds, items);

        List<StaffCandidate> candidates = resolveCandidates(salonId, serviceIds, staffIdOrNull);
        ZoneId zone = config.zone();
        Instant now = clock.instant();
        LocalDate today = now.atZone(zone).toLocalDate();
        LocalDate lastDay = today.plusDays(config.bookingWindowDays());
        if (date.isBefore(today) || date.isAfter(lastDay) || candidates.isEmpty()) {
            return new AvailabilityResponse(date, durationMin, List.of());
        }

        List<FreeSlot> slots = computeSlots(salonId, date, durationMin, candidates, config, now);
        return new AvailabilityResponse(date, durationMin, slots);
    }

    private List<StaffCandidate> resolveCandidates(UUID salonId, List<UUID> serviceIds, UUID staffIdOrNull) {
        if (staffIdOrNull == null) {
            return staffService.qualifiedStylists(salonId, serviceIds);
        }
        StaffCandidate chosen = staffService.activeCandidate(salonId, staffIdOrNull);
        if (!staffService.canDoAll(staffIdOrNull, serviceIds)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "STYLIST_CANNOT_DO_SERVICES",
                    "This stylist does not offer all selected services.");
        }
        return List.of(chosen);
    }

    private List<FreeSlot> computeSlots(
            UUID salonId,
            LocalDate date,
            int durationMin,
            List<StaffCandidate> candidates,
            SalonBookingConfig config,
            Instant now) {
        ZoneId zone = config.zone();
        List<UUID> candidateIds = candidates.stream().map(StaffCandidate::id).toList();
        Instant dayStart = date.atStartOfDay(zone).toInstant();
        Instant dayEnd = date.plusDays(1).atStartOfDay(zone).toInstant();

        Map<UUID, List<HoursBlock>> hoursByStaff = staffService
                .weeklyHoursForAll(candidateIds, date.getDayOfWeek().getValue());
        Map<UUID, List<TimeOff>> timeOffByStaff = staffService.timeOffForAll(candidateIds, dayStart, dayEnd);
        Map<UUID, List<BusyInterval>> bookingsByStaff = busyTimeService
                .activeBookings(salonId, candidateIds, dayStart, dayEnd, now).stream()
                .collect(Collectors.groupingBy(BusyInterval::staffId));

        List<StaffCandidate> ordered = candidates.stream()
                .sorted(Comparator
                        .comparingInt((StaffCandidate c) -> bookingsByStaff.getOrDefault(c.id(), List.of()).size())
                        .thenComparingInt(StaffCandidate::displayOrder)
                        .thenComparing(StaffCandidate::name))
                .toList();

        Instant earliestStart = now.plus(Duration.ofMinutes(config.minNoticeMin()));
        Duration length = Duration.ofMinutes(durationMin);
        Map<Instant, List<UUID>> staffBySlot = new TreeMap<>();

        for (StaffCandidate candidate : ordered) {
            List<TimeRange> working = hoursByStaff.getOrDefault(candidate.id(), List.of()).stream()
                    .map(b -> new TimeRange(
                            date.atTime(b.start()).atZone(zone).toInstant(),
                            date.atTime(b.end()).atZone(zone).toInstant()))
                    .toList();
            if (working.isEmpty()) {
                continue;
            }
            List<TimeRange> busy = combineBusy(
                    timeOffByStaff.getOrDefault(candidate.id(), List.of()),
                    bookingsByStaff.getOrDefault(candidate.id(), List.of()));
            for (Instant start : calculator.freeStarts(
                    working, busy, length, config.slotStepMin(), zone, earliestStart)) {
                staffBySlot.computeIfAbsent(start, ignored -> new ArrayList<>()).add(candidate.id());
            }
        }

        return staffBySlot.entrySet().stream()
                .map(e -> new FreeSlot(e.getKey().atZone(zone).toLocalTime(), e.getKey(), List.copyOf(e.getValue())))
                .toList();
    }

    private static List<TimeRange> combineBusy(List<TimeOff> timeOff, List<BusyInterval> bookings) {
        List<TimeRange> busy = new ArrayList<>(timeOff.size() + bookings.size());
        for (TimeOff off : timeOff) {
            busy.add(new TimeRange(off.getStartsAt(), off.getEndsAt()));
        }
        for (BusyInterval bi : bookings) {
            busy.add(new TimeRange(bi.start(), bi.end()));
        }
        return busy;
    }

    private static int totalDuration(List<UUID> serviceIds, List<ServiceItem> items) {
        Map<UUID, ServiceItem> byId = items.stream().collect(Collectors.toMap(ServiceItem::getId, s -> s));
        return serviceIds.stream().mapToInt(id -> byId.get(id).getDurationMin()).sum();
    }
}
