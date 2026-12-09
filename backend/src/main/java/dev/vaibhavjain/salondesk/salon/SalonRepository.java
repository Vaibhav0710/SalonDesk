package dev.vaibhavjain.salondesk.salon;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface SalonRepository extends JpaRepository<Salon, UUID> {

    boolean existsBySlug(String slug);

    Optional<Salon> findBySlug(String slug);
}
