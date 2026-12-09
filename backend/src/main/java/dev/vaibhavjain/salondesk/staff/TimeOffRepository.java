package dev.vaibhavjain.salondesk.staff;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface TimeOffRepository extends JpaRepository<TimeOff, UUID> {

    List<TimeOff> findByStaffIdOrderByStartsAtAsc(UUID staffId);

    Optional<TimeOff> findByIdAndStaffId(UUID id, UUID staffId);

    List<TimeOff> findByStaffIdAndEndsAtAfterAndStartsAtBeforeOrderByStartsAtAsc(
            UUID staffId, Instant from, Instant to);

    List<TimeOff> findByStaffIdInAndEndsAtAfterAndStartsAtBeforeOrderByStartsAtAsc(
            Collection<UUID> staffIds, Instant from, Instant to);
}
