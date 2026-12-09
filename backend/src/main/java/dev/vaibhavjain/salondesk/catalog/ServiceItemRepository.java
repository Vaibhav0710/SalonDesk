package dev.vaibhavjain.salondesk.catalog;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ServiceItemRepository extends JpaRepository<ServiceItem, UUID> {

    List<ServiceItem> findBySalonIdOrderByActiveDescNameAsc(UUID salonId);

    List<ServiceItem> findBySalonIdAndActiveTrueOrderByNameAsc(UUID salonId);

    Optional<ServiceItem> findByIdAndSalonId(UUID id, UUID salonId);

    List<ServiceItem> findBySalonIdAndIdInAndActiveTrue(UUID salonId, Collection<UUID> ids);
}
