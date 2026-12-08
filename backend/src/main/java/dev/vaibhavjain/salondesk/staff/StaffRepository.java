package dev.vaibhavjain.salondesk.staff;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface StaffRepository extends JpaRepository<Staff, UUID> {

    List<Staff> findBySalonIdOrderByDisplayOrderAscNameAsc(UUID salonId);

    Optional<Staff> findByIdAndSalonId(UUID id, UUID salonId);
}
