package dev.vaibhavjain.salondesk.platform.tenant;

import java.util.UUID;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import dev.vaibhavjain.salondesk.platform.auth.CurrentUser;
import dev.vaibhavjain.salondesk.platform.error.ForbiddenException;

/**
 * The salon of the logged-in user, taken from their session. Every salon query uses this id;
 * a salon id from the URL or request body is never trusted.
 */
@Component
public class TenantContext {

    public UUID salonId() {
        UUID salonId = currentUser().salonId();
        if (salonId == null) {
            throw noSalon();
        }
        return salonId;
    }

    public MemberRole role() {
        String role = currentUser().role();
        if (role == null) {
            throw noSalon();
        }
        return MemberRole.valueOf(role);
    }

    private static CurrentUser currentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof CurrentUser user)) {
            throw new IllegalStateException("TenantContext used on a request without a logged-in user");
        }
        return user;
    }

    private static ForbiddenException noSalon() {
        return new ForbiddenException("NO_SALON", "This account does not belong to a salon.");
    }
}
