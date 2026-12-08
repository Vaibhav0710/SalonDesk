package dev.vaibhavjain.salondesk.platform.tenant;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface SalonMemberRepository extends JpaRepository<SalonMember, UUID> {

    Optional<SalonMember> findByUserId(UUID userId);

    boolean existsByStaffId(UUID staffId);

    List<SalonMember> findBySalonIdAndStaffIdIsNotNull(UUID salonId);
}
