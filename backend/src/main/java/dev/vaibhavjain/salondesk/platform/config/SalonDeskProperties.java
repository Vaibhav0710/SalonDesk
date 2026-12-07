package dev.vaibhavjain.salondesk.platform.config;

import java.util.List;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * App settings that must be present at startup. A missing or blank value stops the app
 * instead of failing later on the first request.
 *
 * @param adminEmail           email of the platform admin created on first start
 * @param adminInitialPassword one-time password for that admin; must be changed at first login
 * @param allowedOrigins       web origins allowed to call the API (CORS)
 */
@Validated
@ConfigurationProperties(prefix = "salondesk")
public record SalonDeskProperties(
        @NotBlank @Email String adminEmail,
        @NotBlank String adminInitialPassword,
        @NotEmpty List<@NotBlank String> allowedOrigins) {
}
