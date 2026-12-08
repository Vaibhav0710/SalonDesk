package dev.vaibhavjain.salondesk.platform.auth;

import java.time.Instant;
import java.util.UUID;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** A login account: the platform admin, a salon owner or a staff member. */
@Entity
@Table(name = "app_user")
public class AppUser {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private String email;

    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    @Column(name = "full_name", nullable = false)
    private String fullName;

    @Column(name = "must_change_password", nullable = false)
    private boolean mustChangePassword;

    @Column(name = "platform_admin", nullable = false)
    private boolean platformAdmin;

    @Column(nullable = false)
    private boolean enabled;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected AppUser() {
        // for JPA
    }

    /** The first platform admin. Must change the password at first login. */
    public static AppUser newPlatformAdmin(String email, String passwordHash) {
        AppUser user = new AppUser();
        user.email = email;
        user.passwordHash = passwordHash;
        user.fullName = "Platform admin";
        user.mustChangePassword = true;
        user.platformAdmin = true;
        user.enabled = true;
        return user;
    }

    /** A salon owner or staff login with a temporary password that must be changed at first login. */
    public static AppUser newSalonUser(String email, String passwordHash, String fullName) {
        AppUser user = new AppUser();
        user.email = email;
        user.passwordHash = passwordHash;
        user.fullName = fullName;
        user.mustChangePassword = true;
        user.platformAdmin = false;
        user.enabled = true;
        return user;
    }

    /** Sets a password the user chose themselves, so they no longer have to change it. */
    public void changePassword(String newPasswordHash) {
        this.passwordHash = newPasswordHash;
        this.mustChangePassword = false;
    }

    public UUID getId() {
        return id;
    }

    public String getEmail() {
        return email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public String getFullName() {
        return fullName;
    }

    public boolean isMustChangePassword() {
        return mustChangePassword;
    }

    public boolean isPlatformAdmin() {
        return platformAdmin;
    }

    public boolean isEnabled() {
        return enabled;
    }
}
