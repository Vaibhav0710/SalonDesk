package dev.vaibhavjain.salondesk.staff;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import jakarta.persistence.LockModeType;

public interface StaffRepository extends JpaRepository<Staff, UUID> {

    List<Staff> findBySalonIdOrderByDisplayOrderAscNameAsc(UUID salonId);

    List<Staff> findBySalonIdAndActiveTrueOrderByDisplayOrderAscNameAsc(UUID salonId);

    Optional<Staff> findByIdAndSalonId(UUID id, UUID salonId);

    Optional<Staff> findByIdAndSalonIdAndActiveTrue(UUID id, UUID salonId);

    /** Row lock (SELECT ... FOR UPDATE) so bookings for one stylist are made one at a time. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM Staff s WHERE s.id = :id AND s.salonId = :salonId AND s.active = true")
    Optional<Staff> lockActive(UUID id, UUID salonId);

    @Query("""
            SELECT s FROM Staff s
            WHERE s.salonId = :salonId AND s.active = true
              AND (SELECT COUNT(DISTINCT link.serviceId) FROM StaffServiceLink link
                   WHERE link.staffId = s.id AND link.serviceId IN :serviceIds) = :serviceCount
            ORDER BY s.displayOrder ASC, s.name ASC
            """)
    List<Staff> findQualifiedActive(UUID salonId, Collection<UUID> serviceIds, long serviceCount);
}
