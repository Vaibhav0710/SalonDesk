package dev.vaibhavjain.salondesk.platform.tenant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import dev.vaibhavjain.salondesk.platform.auth.CurrentUser;
import dev.vaibhavjain.salondesk.platform.error.ForbiddenException;

class TenantContextTest {

    private final TenantContext tenant = new TenantContext();

    @AfterEach
    void clearLogin() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void returnsSalonAndRoleOfLoggedInMember() {
        UUID salonId = UUID.randomUUID();
        logIn(new CurrentUser(UUID.randomUUID(), "owner@x.com", false, false, salonId, "OWNER"));

        assertThat(tenant.salonId()).isEqualTo(salonId);
        assertThat(tenant.role()).isEqualTo(MemberRole.OWNER);
    }

    @Test
    void userWithoutSalonGetsNoSalonError() {
        logIn(new CurrentUser(UUID.randomUUID(), "admin@x.com", true, false, null, null));

        assertThatThrownBy(tenant::salonId)
                .isInstanceOf(ForbiddenException.class)
                .hasFieldOrPropertyWithValue("code", "NO_SALON");
    }

    private static void logIn(CurrentUser user) {
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(user, null, user.authorities()));
    }
}
