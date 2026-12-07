package dev.vaibhavjain.salondesk.platform.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

class SalonDeskPropertiesTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(PropertiesConfig.class);

    @Test
    void startupFailsWhenAdminEmailMissing() {
        runner.withPropertyValues(
                        "salondesk.admin-initial-password=change-me-please",
                        "salondesk.allowed-origins=http://localhost:5173")
                .run(context -> assertThat(context).hasFailed());
    }

    @Test
    void startupFailsWhenAllowedOriginsEmpty() {
        runner.withPropertyValues(
                        "salondesk.admin-email=admin@example.com",
                        "salondesk.admin-initial-password=change-me-please",
                        "salondesk.allowed-origins=")
                .run(context -> assertThat(context).hasFailed());
    }

    @Test
    void bindsAllValuesWhenPresent() {
        runner.withPropertyValues(
                        "salondesk.admin-email=admin@example.com",
                        "salondesk.admin-initial-password=change-me-please",
                        "salondesk.allowed-origins=http://localhost:5173,https://app.example.com")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    SalonDeskProperties props = context.getBean(SalonDeskProperties.class);
                    assertThat(props.adminEmail()).isEqualTo("admin@example.com");
                    assertThat(props.allowedOrigins())
                            .containsExactly("http://localhost:5173", "https://app.example.com");
                });
    }

    @Configuration
    @EnableConfigurationProperties(SalonDeskProperties.class)
    static class PropertiesConfig {
    }
}
