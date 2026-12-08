package dev.vaibhavjain.salondesk.platform.auth;

import java.security.SecureRandom;
import java.util.Locale;
import java.util.UUID;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dev.vaibhavjain.salondesk.platform.error.ConflictException;

/** Creates login accounts for salon owners and staff, with a temporary password they must change. */
@Service
public class AccountService {

    /** No 0/O, 1/l/I: the password is read out or typed from a phone. */
    private static final String PASSWORD_CHARS = "ABCDEFGHJKMNPQRSTUVWXYZabcdefghjkmnpqrstuvwxyz23456789";
    private static final int TEMPORARY_PASSWORD_LENGTH = 14;

    private final AppUserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final SecureRandom random = new SecureRandom();

    public AccountService(AppUserRepository users, PasswordEncoder passwordEncoder) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
    }

    public record NewAccount(UUID userId, String email, String temporaryPassword) {}

    public static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    /** Throws 409 EMAIL_TAKEN if any account already uses this email. */
    public void requireEmailFree(String email) {
        if (users.existsByEmail(normalizeEmail(email))) {
            throw new ConflictException("EMAIL_TAKEN", "An account with this email already exists.");
        }
    }

    @Transactional
    public NewAccount createWithTemporaryPassword(String email, String fullName) {
        requireEmailFree(email);
        String temporaryPassword = randomPassword();
        AppUser user = users.save(AppUser.newSalonUser(
                normalizeEmail(email), passwordEncoder.encode(temporaryPassword), fullName.trim()));
        return new NewAccount(user.getId(), user.getEmail(), temporaryPassword);
    }

    private String randomPassword() {
        StringBuilder password = new StringBuilder(TEMPORARY_PASSWORD_LENGTH);
        for (int i = 0; i < TEMPORARY_PASSWORD_LENGTH; i++) {
            password.append(PASSWORD_CHARS.charAt(random.nextInt(PASSWORD_CHARS.length())));
        }
        return password.toString();
    }
}
