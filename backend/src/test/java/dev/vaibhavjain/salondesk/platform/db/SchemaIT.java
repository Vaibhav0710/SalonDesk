package dev.vaibhavjain.salondesk.platform.db;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

import dev.vaibhavjain.salondesk.platform.testsupport.PostgresIT;

/**
 * Checks the rules the database itself enforces, with plain SQL inserts.
 * The most important one: a stylist can never have two active bookings at overlapping times.
 */
class SchemaIT extends PostgresIT {

    private UUID salonId;
    private UUID staffId;
    private UUID customerId;

    @BeforeEach
    void setUp() {
        truncateAll();
        salonId = insertSalon("glamour-studio");
        staffId = insertStaff(salonId, "Ravi");
        customerId = insertCustomer(salonId, "9000000001");
    }

    @Test
    void overlappingActiveBookingsForSameStaffAreRejected() {
        insertBooking(staffId, "10:00", "11:00", "CONFIRMED");

        assertThatThrownBy(() -> insertBooking(staffId, "10:30", "11:30", "PENDING"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("booking_no_overlap");
    }

    @Test
    void backToBackBookingsAreAllowed() {
        insertBooking(staffId, "10:00", "11:00", "CONFIRMED");

        assertThatCode(() -> insertBooking(staffId, "11:00", "12:00", "CONFIRMED"))
                .doesNotThrowAnyException();
    }

    @Test
    void cancelledOrExpiredBookingDoesNotBlockSlot() {
        insertBooking(staffId, "10:00", "11:00", "CANCELLED");
        insertBooking(staffId, "10:00", "11:00", "EXPIRED");

        assertThatCode(() -> insertBooking(staffId, "10:00", "11:00", "CONFIRMED"))
                .doesNotThrowAnyException();
    }

    @Test
    void differentStaffCanShareTheSameTime() {
        UUID otherStaffId = insertStaff(salonId, "Meena");
        insertBooking(staffId, "10:00", "11:00", "CONFIRMED");

        assertThatCode(() -> insertBooking(otherStaffId, "10:00", "11:00", "CONFIRMED"))
                .doesNotThrowAnyException();
    }

    @Test
    void bookingMustEndAfterItStarts() {
        assertThatThrownBy(() -> insertBooking(staffId, "11:00", "10:00", "CONFIRMED"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("booking_time_order");
    }

    @Test
    void bookingCannotUseStaffFromAnotherSalon() {
        UUID otherSalonId = insertSalon("other-salon");
        UUID otherSalonStaffId = insertStaff(otherSalonId, "Asha");

        assertThatThrownBy(() -> insertBooking(otherSalonStaffId, "10:00", "11:00", "CONFIRMED"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("booking_staff_same_salon");
    }

    @Test
    void negativePriceIsRejected() {
        assertThatThrownBy(() -> jdbc.update(
                        "INSERT INTO service (salon_id, name, price_paise, duration_min) VALUES (?, 'Haircut', -1, 30)",
                        salonId))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void customerPhoneMustBeTenDigits() {
        assertThatThrownBy(() -> insertCustomer(salonId, "12345"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void samePhoneCannotBeAddedTwiceInOneSalon() {
        assertThatThrownBy(() -> insertCustomer(salonId, "9000000001"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    private UUID insertSalon(String slug) {
        return jdbc.queryForObject(
                "INSERT INTO salon (slug, name, phone) VALUES (?, 'Test Salon', '9876543210') RETURNING id",
                UUID.class, slug);
    }

    private UUID insertStaff(UUID salon, String name) {
        return jdbc.queryForObject(
                "INSERT INTO staff (salon_id, name) VALUES (?, ?) RETURNING id",
                UUID.class, salon, name);
    }

    private UUID insertCustomer(UUID salon, String phone) {
        return jdbc.queryForObject(
                "INSERT INTO customer (salon_id, phone, name) VALUES (?, ?, 'Priya') RETURNING id",
                UUID.class, salon, phone);
    }

    /** Inserts a booking for the test salon on 15 Dec 2026 (times in IST). */
    private void insertBooking(UUID staff, String startTime, String endTime, String status) {
        jdbc.update(
                """
                INSERT INTO booking (salon_id, staff_id, customer_id, starts_at, ends_at, status, source, total_paise)
                VALUES (?, ?, ?, ?::timestamptz, ?::timestamptz, ?, 'ONLINE', 50000)
                """,
                salonId, staff, customerId,
                "2026-12-15 " + startTime + "+05:30", "2026-12-15 " + endTime + "+05:30", status);
    }
}
