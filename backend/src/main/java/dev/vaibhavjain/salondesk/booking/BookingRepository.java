package dev.vaibhavjain.salondesk.booking;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface BookingRepository extends JpaRepository<Booking, UUID> {

    @Query("""
            SELECT b FROM Booking b
            WHERE b.salonId = :salonId
              AND b.staffId IN :staffIds
              AND b.endsAt > :from
              AND b.startsAt < :to
              AND (b.status = dev.vaibhavjain.salondesk.booking.BookingStatus.CONFIRMED
                   OR (b.status = dev.vaibhavjain.salondesk.booking.BookingStatus.PENDING
                       AND b.expiresAt > :now))
            ORDER BY b.startsAt ASC
            """)
    List<Booking> findActiveOverlapping(
            UUID salonId, Collection<UUID> staffIds, Instant from, Instant to, Instant now);

    @Query("""
            SELECT COUNT(b) FROM Booking b
            WHERE b.salonId = :salonId
              AND b.customerId = :customerId
              AND b.endsAt > :now
              AND (b.status = dev.vaibhavjain.salondesk.booking.BookingStatus.CONFIRMED
                   OR (b.status = dev.vaibhavjain.salondesk.booking.BookingStatus.PENDING
                       AND b.expiresAt > :now))
            """)
    long countActiveUpcoming(UUID salonId, UUID customerId, Instant now);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE Booking b
            SET b.status = dev.vaibhavjain.salondesk.booking.BookingStatus.EXPIRED,
                b.updatedAt = :now
            WHERE b.staffId = :staffId
              AND b.status = dev.vaibhavjain.salondesk.booking.BookingStatus.PENDING
              AND b.expiresAt <= :now
            """)
    int expireOverdueForStaff(UUID staffId, Instant now);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE Booking b
            SET b.status = dev.vaibhavjain.salondesk.booking.BookingStatus.EXPIRED,
                b.updatedAt = :now
            WHERE b.status = dev.vaibhavjain.salondesk.booking.BookingStatus.PENDING
              AND b.expiresAt <= :now
            """)
    int expireOverdue(Instant now);

    Optional<Booking> findByManageTokenHash(String manageTokenHash);
}
