package dev.vaibhavjain.salondesk.staff;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface WorkingHoursRepository extends JpaRepository<WorkingHours, UUID> {

    List<WorkingHours> findByStaffIdOrderByDayOfWeekAscStartTimeAsc(UUID staffId);

    List<WorkingHours> findByStaffIdInOrderByDayOfWeekAscStartTimeAsc(Collection<UUID> staffIds);

    void deleteByStaffId(UUID staffId);
}
