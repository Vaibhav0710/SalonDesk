package dev.vaibhavjain.salondesk;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration;

// Logins come from our own app_user table, so Spring Boot's default in-memory user is switched off.
@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
@ConfigurationPropertiesScan
public class SalonDeskApplication {

    public static void main(String[] args) {
        SpringApplication.run(SalonDeskApplication.class, args);
    }
}
