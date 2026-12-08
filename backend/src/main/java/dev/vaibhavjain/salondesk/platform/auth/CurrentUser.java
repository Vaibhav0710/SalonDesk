package dev.vaibhavjain.salondesk.platform.auth;

import java.io.Serializable;
import java.security.Principal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

/**
 * The logged-in user, kept in the session. salonId and role are null for a user with no salon (the platform admin).
 * Stored in the database session table, so it must stay Serializable.
 * Its name is the user id, which Spring Session saves next to the session (no email in that column).
 */
public record CurrentUser(
        UUID userId,
        String email,
        boolean platformAdmin,
        boolean mustChangePassword,
        UUID salonId,
        String role) implements Principal, Serializable {

    @Override
    public String getName() {
        return userId.toString();
    }

    public List<GrantedAuthority> authorities() {
        List<GrantedAuthority> authorities = new ArrayList<>();
        if (platformAdmin) {
            authorities.add(new SimpleGrantedAuthority("ROLE_ADMIN"));
        }
        if (role != null) {
            authorities.add(new SimpleGrantedAuthority("ROLE_" + role));
        }
        return authorities;
    }

    public CurrentUser withPasswordChanged() {
        return new CurrentUser(userId, email, platformAdmin, false, salonId, role);
    }
}
