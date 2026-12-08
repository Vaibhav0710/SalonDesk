package dev.vaibhavjain.salondesk.platform.auth;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dev.vaibhavjain.salondesk.platform.auth.dto.ChangePasswordRequest;
import dev.vaibhavjain.salondesk.platform.auth.dto.LoginRequest;
import dev.vaibhavjain.salondesk.platform.auth.dto.MeResponse;
import dev.vaibhavjain.salondesk.platform.error.ApiException;
import dev.vaibhavjain.salondesk.platform.error.NotFoundException;
import dev.vaibhavjain.salondesk.platform.tenant.SalonMember;
import dev.vaibhavjain.salondesk.platform.tenant.SalonMemberRepository;

/** Checks passwords and builds the session user. Sessions themselves are handled in AuthController. */
@Service
public class AuthService {

    /** BCrypt only looks at the first 72 bytes, and Spring refuses longer passwords. */
    private static final int BCRYPT_MAX_BYTES = 72;

    private final AppUserRepository users;
    private final SalonMemberRepository members;
    private final PasswordEncoder passwordEncoder;
    private final LoginRateLimiter rateLimiter;
    /** Compared against when the email is unknown, so both cases take the same time. */
    private final String unknownUserHash;

    public AuthService(AppUserRepository users, SalonMemberRepository members, PasswordEncoder passwordEncoder,
            LoginRateLimiter rateLimiter) {
        this.users = users;
        this.members = members;
        this.passwordEncoder = passwordEncoder;
        this.rateLimiter = rateLimiter;
        this.unknownUserHash = passwordEncoder.encode("unknown-user-placeholder");
    }

    @Transactional(readOnly = true)
    public CurrentUser login(LoginRequest request) {
        String email = AccountService.normalizeEmail(request.email());
        if (!rateLimiter.tryAcquire(email)) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "TOO_MANY_ATTEMPTS",
                    "Too many login attempts. Please try again in 15 minutes.");
        }
        AppUser user = users.findByEmail(email).orElse(null);
        if (!passwordMatches(request.password(), user) || !user.isEnabled()) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "Email or password is wrong.");
        }
        rateLimiter.reset(email);
        return toCurrentUser(user);
    }

    @Transactional(readOnly = true)
    public MeResponse me(UUID userId) {
        AppUser user = users.findById(userId).orElseThrow(() -> new NotFoundException("User"));
        SalonMember membership = members.findByUserId(userId).orElse(null);
        return new MeResponse(user.getId(), user.getEmail(), user.getFullName(), user.isPlatformAdmin(),
                user.isMustChangePassword(),
                membership == null ? null : membership.getSalonId(),
                membership == null ? null : membership.getRole().name());
    }

    @Transactional
    public void changePassword(UUID userId, ChangePasswordRequest request) {
        AppUser user = users.findById(userId).orElseThrow(() -> new NotFoundException("User"));
        if (!passwordMatches(request.currentPassword(), user)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "WRONG_CURRENT_PASSWORD", "The current password is wrong.");
        }
        if (isTooLongForBcrypt(request.newPassword())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "PASSWORD_TOO_LONG", "The new password is too long.");
        }
        user.changePassword(passwordEncoder.encode(request.newPassword()));
    }

    /** False for an unknown user too, after the same amount of work. */
    private boolean passwordMatches(String password, AppUser user) {
        if (isTooLongForBcrypt(password)) {
            return false;
        }
        String hash = user == null ? unknownUserHash : user.getPasswordHash();
        boolean matches = passwordEncoder.matches(password, hash);
        return user != null && matches;
    }

    private static boolean isTooLongForBcrypt(String password) {
        return password.getBytes(StandardCharsets.UTF_8).length > BCRYPT_MAX_BYTES;
    }

    private CurrentUser toCurrentUser(AppUser user) {
        SalonMember membership = members.findByUserId(user.getId()).orElse(null);
        return new CurrentUser(user.getId(), user.getEmail(), user.isPlatformAdmin(), user.isMustChangePassword(),
                membership == null ? null : membership.getSalonId(),
                membership == null ? null : membership.getRole().name());
    }
}
