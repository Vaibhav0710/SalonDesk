package dev.vaibhavjain.salondesk.platform.auth;

import java.io.IOException;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import dev.vaibhavjain.salondesk.platform.error.ErrorResponseWriter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/** A user who still has a temporary password may only see who they are, change the password, or log out. */
public class PasswordChangeRequiredFilter extends OncePerRequestFilter {

    private static final Set<String> ALLOWED_PATHS = Set.of(
            "/api/auth/me", "/api/auth/password", "/api/auth/logout", "/api/auth/login", "/api/auth/csrf");

    private final ErrorResponseWriter errorWriter;

    public PasswordChangeRequiredFilter(ErrorResponseWriter errorWriter) {
        this.errorWriter = errorWriter;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        boolean mustChange = auth != null && auth.getPrincipal() instanceof CurrentUser user
                && user.mustChangePassword();
        if (mustChange && !ALLOWED_PATHS.contains(request.getRequestURI())) {
            errorWriter.write(response, HttpStatus.FORBIDDEN, "PASSWORD_CHANGE_REQUIRED",
                    "Please change your password first.");
            return;
        }
        chain.doFilter(request, response);
    }
}
