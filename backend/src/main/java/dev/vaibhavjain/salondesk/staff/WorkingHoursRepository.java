package dev.vaibhavjain.salondesk.staff;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface WorkingHoursRepository extends JpaRepository<WorkingHours, UUID> {

    List<WorkingHours> findByStaffIdOrderByDayOfWeekAscStartTimeAsc(UUID staffId);

    List<WorkingHours> findByStaffIdInOrderByDayOfWeekAscStartTimeAsc(Collection<UUID> staffIds);

    List<WorkingHours> findByStaffIdInAndDayOfWeekOrderByStartTimeAsc(Collection<UUID> staffIds, int dayOfWeek);

    void deleteByStaffId(UUID staffId);
}
