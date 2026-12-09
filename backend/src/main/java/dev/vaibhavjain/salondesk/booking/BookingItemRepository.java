package dev.vaibhavjain.salondesk.booking;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface BookingItemRepository extends JpaRepository<BookingItem, UUID> {

    List<BookingItem> findByBookingIdOrderByPositionAsc(UUID bookingId);
}
