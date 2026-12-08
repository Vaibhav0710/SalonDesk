package dev.vaibhavjain.salondesk.platform.auth;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface AppUserRepository extends JpaRepository<AppUser, UUID> {

    /** Emails are stored lower-cased, so pass a lower-cased email. */
    Optional<AppUser> findByEmail(String email);

    boolean existsByEmail(String email);

    /** The salon this user belongs to and their role there, if any. */
    @Query(value = "SELECT salon_id AS salonId, role FROM salon_member WHERE user_id = :userId", nativeQuery = true)
    Optional<Membership> findMembership(UUID userId);

    interface Membership {
        UUID getSalonId();

        String getRole();
    }
}
