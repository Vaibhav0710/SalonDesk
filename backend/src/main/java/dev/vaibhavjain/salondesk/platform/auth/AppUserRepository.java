package dev.vaibhavjain.salondesk.platform.auth;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface AppUserRepository extends JpaRepository<AppUser, UUID> {

    /** Emails are stored lower-cased, so pass a lower-cased email. */
    Optional<AppUser> findByEmail(String email);

    boolean existsByEmail(String email);
}
