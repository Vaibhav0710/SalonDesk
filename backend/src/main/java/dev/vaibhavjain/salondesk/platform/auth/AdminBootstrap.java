package dev.vaibhavjain.salondesk.platform.auth;

import java.util.Locale;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import dev.vaibhavjain.salondesk.platform.config.SalonDeskProperties;

/** On startup, creates the platform admin from the settings if that account does not exist yet. */
@Component
public class AdminBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);

    private final SalonDeskProperties properties;
    private final AppUserRepository users;
    private final PasswordEncoder passwordEncoder;

    public AdminBootstrap(SalonDeskProperties properties, AppUserRepository users, PasswordEncoder passwordEncoder) {
        this.properties = properties;
        this.users = users;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(ApplicationArguments args) {
        createAdminIfMissing();
    }

    @Transactional
    public void createAdminIfMissing() {
        String email = properties.adminEmail().trim().toLowerCase(Locale.ROOT);
        if (users.existsByEmail(email)) {
            return;
        }
        String hash = passwordEncoder.encode(properties.adminInitialPassword());
        users.save(AppUser.newPlatformAdmin(email, hash));
        log.info("Created the platform admin account; its password must be changed at first login");
    }
}
