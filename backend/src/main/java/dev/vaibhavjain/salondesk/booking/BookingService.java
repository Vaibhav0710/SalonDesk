package dev.vaibhavjain.salondesk.booking;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

import org.hibernate.exception.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dev.vaibhavjain.salondesk.availability.AvailabilityService;
import dev.vaibhavjain.salondesk.availability.dto.AvailabilityResponse;
import dev.vaibhavjain.salondesk.availability.dto.FreeSlot;
import dev.vaibhavjain.salondesk.booking.dto.BookedService;
import dev.vaibhavjain.salondesk.booking.dto.BookingConfirmation;
import dev.vaibhavjain.salondesk.booking.dto.BookingView;
import dev.vaibhavjain.salondesk.booking.dto.CreateBookingRequest;
import dev.vaibhavjain.salondesk.catalog.CatalogService;
import dev.vaibhavjain.salondesk.catalog.ServiceItem;
import dev.vaibhavjain.salondesk.customer.Customer;
import dev.vaibhavjain.salondesk.customer.CustomerService;
import dev.vaibhavjain.salondesk.platform.error.ConflictException;
import dev.vaibhavjain.salondesk.platform.error.ForbiddenException;
import dev.vaibhavjain.salondesk.platform.error.NotFoundException;
import dev.vaibhavjain.salondesk.salon.PublicSalonService;
import dev.vaibhavjain.salondesk.salon.SalonSettingsService;
import dev.vaibhavjain.salondesk.salon.dto.SalonBookingConfig;
import dev.vaibhavjain.salondesk.staff.StaffService;

/** Creates online bookings with server-side pricing, spam limits and clash protection (FR8, FR11). */
@Service
public class BookingService {

    private static final Logger log = LoggerFactory.getLogger(BookingService.class);
    private static final int MAX_ACTIVE_UPCOMING_BOOKINGS = 2;
    private static final String OVERLAP_CONSTRAINT = "booking_no_overlap";
    private static final String SLOT_TAKEN_MESSAGE = "That time was just booked. Please pick another.";

    private final PublicSalonService publicSalons;
    private final SalonSettingsService salonSettings;
    private final CatalogService catalog;
    private final StaffService staffService;
    private final AvailabilityService availability;
    private final CustomerService customerService;
    private final BookingRepository bookings;
    private final BookingItemRepository bookingItems;
    private final ManageTokens manageTokens;
    private final Clock clock;

    public BookingService(
            PublicSalonService publicSalons,
            SalonSettingsService salonSettings,
            CatalogService catalog,
            StaffService staffService,
            AvailabilityService availability,
            CustomerService customerService,
            BookingRepository bookings,
            BookingItemRepository bookingItems,
            ManageTokens manageTokens,
            Clock clock) {
        this.publicSalons = publicSalons;
        this.salonSettings = salonSettings;
        this.catalog = catalog;
        this.staffService = staffService;
        this.availability = availability;
        this.customerService = customerService;
        this.bookings = bookings;
        this.bookingItems = bookingItems;
        this.manageTokens = manageTokens;
        this.clock = clock;
    }

    @Transactional
    public BookingConfirmation createOnline(String slug, CreateBookingRequest request) {
        UUID salonId = publicSalons.activeSalonId(slug);
        SalonBookingConfig config = salonSettings.bookingConfig(salonId);
        List<ServiceItem> items = catalog.findActiveForSalon(salonId, request.serviceIds());
        Map<UUID, ServiceItem> itemsById = items.stream().collect(Collectors.toMap(ServiceItem::getId, s -> s));
        List<BookedService> bookedServices = toBookedServices(request.serviceIds(), itemsById);
        long totalPaise = bookedServices.stream().mapToLong(BookedService::pricePaise).sum();
        int totalDurationMin = bookedServices.stream().mapToInt(BookedService::durationMin).sum();

        Instant now = clock.instant();
        if (customerService.isBlocked(salonId, request.phone())) {
            throw new ForbiddenException("PHONE_BLOCKED",
                    "Online booking is not available for this number. Please call the salon.");
        }
        checkActiveBookingLimit(salonId, request.phone(), now);

        UUID chosenStaffId = findFreeSlot(salonId, request, request.staffId()).staffIds().getFirst();
        // Two inserts racing on the exclusion constraint can deadlock each other, so bookings for
        // one stylist go one at a time: lock the stylist, then check the slot again.
        staffService.lockForBooking(salonId, chosenStaffId);
        FreeSlot slot = findFreeSlot(salonId, request, chosenStaffId);
        String stylistName = staffService.activeCandidate(salonId, chosenStaffId).name();

        bookings.expireOverdueForStaff(chosenStaffId, now);

        Customer customer = customerService.findOrCreate(salonId, request.phone(), request.customerName());
        Instant startsAt = slot.startsAt();
        Instant endsAt = startsAt.plus(Duration.ofMinutes(totalDurationMin));
        BookingStatus status = config.autoConfirm() ? BookingStatus.CONFIRMED : BookingStatus.PENDING;
        Instant expiresAt = status == BookingStatus.PENDING
                ? now.plus(Duration.ofMinutes(config.pendingExpiryMin()))
                : null;
        String rawToken = manageTokens.newToken();
        String tokenHash = ManageTokens.hash(rawToken);

        Booking saved = saveBookingGuarded(Booking.createOnline(
                salonId,
                chosenStaffId,
                customer.getId(),
                startsAt,
                endsAt,
                status,
                totalPaise,
                expiresAt,
                tokenHash,
                blankToNull(request.notes())));
        saveItems(saved.getId(), request.serviceIds(), itemsById);

        log.info("Created online booking {} in salon {} for staff {} status {}",
                saved.getId(), salonId, chosenStaffId, status);

        return new BookingConfirmation(
                config.name(),
                status.name(),
                request.date(),
                slot.time(),
                startsAt,
                endsAt,
                stylistName,
                bookedServices,
                totalPaise,
                rawToken);
    }

    @Transactional(readOnly = true)
    public BookingView view(String token) {
        Booking booking = findByToken(token);
        SalonBookingConfig config = salonSettings.bookingConfig(booking.getSalonId());
        return toBookingView(booking, config, clock.instant());
    }

    @Transactional
    public BookingView cancelByCustomer(String token) {
        Booking booking = findByToken(token);
        SalonBookingConfig config = salonSettings.bookingConfig(booking.getSalonId());
        Instant now = clock.instant();
        cancelRejection(booking, config.minNoticeMin(), now).ifPresent(conflict -> {
            throw conflict;
        });
        booking.cancel();
        bookings.saveAndFlush(booking);
        log.info("Cancelled booking {} by customer in salon {}", booking.getId(), booking.getSalonId());
        return toBookingView(booking, config, now);
    }

    @Transactional
    public int expireOverdue(Instant now) {
        return bookings.expireOverdue(now);
    }

    private Booking findByToken(String token) {
        if (token == null || token.isBlank()) {
            throw new NotFoundException("Booking");
        }
        return bookings.findByManageTokenHash(ManageTokens.hash(token))
                .orElseThrow(() -> new NotFoundException("Booking"));
    }

    private BookingView toBookingView(Booking booking, SalonBookingConfig config, Instant now) {
        ZonedDateTime startLocal = booking.getStartsAt().atZone(config.zone());
        String stylistName = staffService.stylistName(booking.getSalonId(), booking.getStaffId());
        List<BookedService> services = bookingItems.findByBookingIdOrderByPositionAsc(booking.getId()).stream()
                .map(item -> new BookedService(item.getServiceName(), item.getPricePaise(), item.getDurationMin()))
                .toList();
        boolean canCancel = cancelRejection(booking, config.minNoticeMin(), now).isEmpty();
        return new BookingView(
                config.name(),
                config.phone(),
                config.address(),
                booking.getStatus().name(),
                startLocal.toLocalDate(),
                startLocal.toLocalTime(),
                booking.getStartsAt(),
                booking.getEndsAt(),
                stylistName,
                services,
                booking.getTotalPaise(),
                canCancel);
    }

    private static Optional<ConflictException> cancelRejection(Booking booking, int minNoticeMin, Instant now) {
        if (!booking.getStatus().isCustomerCancellable()) {
            return Optional.of(new ConflictException("NOT_CANCELLABLE",
                    "This booking can no longer be cancelled."));
        }
        Instant deadline = booking.getStartsAt().minus(Duration.ofMinutes(minNoticeMin));
        if (now.isAfter(deadline)) {
            return Optional.of(new ConflictException("TOO_LATE_TO_CANCEL",
                    "Please call the salon to cancel."));
        }
        return Optional.empty();
    }

    private void checkActiveBookingLimit(UUID salonId, String phone, Instant now) {
        customerService.findId(salonId, phone).ifPresent(customerId -> {
            if (bookings.countActiveUpcoming(salonId, customerId, now) >= MAX_ACTIVE_UPCOMING_BOOKINGS) {
                throw new ConflictException("TOO_MANY_BOOKINGS",
                        "You already have 2 upcoming bookings at this salon.");
            }
        });
    }

    private FreeSlot findFreeSlot(UUID salonId, CreateBookingRequest request, UUID staffIdOrNull) {
        AvailabilityResponse response = availability.freeSlots(
                salonId, request.date(), request.serviceIds(), staffIdOrNull);
        return response.slots().stream()
                .filter(s -> s.time().equals(request.time()) && !s.staffIds().isEmpty())
                .findFirst()
                .orElseThrow(() -> new ConflictException("SLOT_TAKEN", SLOT_TAKEN_MESSAGE));
    }

    private Booking saveBookingGuarded(Booking booking) {
        try {
            return bookings.saveAndFlush(booking);
        } catch (DataIntegrityViolationException ex) {
            if (isOverlapViolation(ex)) {
                throw new ConflictException("SLOT_TAKEN", SLOT_TAKEN_MESSAGE);
            }
            throw ex;
        }
    }

    private void saveItems(UUID bookingId, List<UUID> serviceIds, Map<UUID, ServiceItem> itemsById) {
        List<BookingItem> rows = new ArrayList<>(serviceIds.size());
        for (int i = 0; i < serviceIds.size(); i++) {
            ServiceItem item = itemsById.get(serviceIds.get(i));
            rows.add(BookingItem.of(
                    bookingId, item.getId(), item.getName(), item.getPricePaise(), item.getDurationMin(), i));
        }
        bookingItems.saveAll(rows);
        bookingItems.flush();
    }

    private static List<BookedService> toBookedServices(
            List<UUID> serviceIds, Map<UUID, ServiceItem> itemsById) {
        return serviceIds.stream()
                .map(itemsById::get)
                .map(s -> new BookedService(s.getName(), s.getPricePaise(), s.getDurationMin()))
                .toList();
    }

    private static boolean isOverlapViolation(DataIntegrityViolationException ex) {
        for (Throwable t = ex; t != null; t = t.getCause()) {
            if (t instanceof ConstraintViolationException cve
                    && OVERLAP_CONSTRAINT.equalsIgnoreCase(cve.getConstraintName())) {
                return true;
            }
            if (t.getMessage() != null && t.getMessage().contains(OVERLAP_CONSTRAINT)) {
                return true;
            }
        }
        return false;
    }

    private static String blankToNull(String text) {
        return text == null || text.isBlank() ? null : text.trim();
    }
}
