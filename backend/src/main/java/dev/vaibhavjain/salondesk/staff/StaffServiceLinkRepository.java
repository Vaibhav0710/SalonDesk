package dev.vaibhavjain.salondesk.staff;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface StaffServiceLinkRepository extends JpaRepository<StaffServiceLink, StaffServiceLink.LinkId> {

    List<StaffServiceLink> findByStaffId(UUID staffId);

    List<StaffServiceLink> findByStaffIdIn(Collection<UUID> staffIds);

    void deleteByStaffId(UUID staffId);

    long countByStaffIdAndServiceIdIn(UUID staffId, Collection<UUID> serviceIds);
}
