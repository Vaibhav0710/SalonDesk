package dev.vaibhavjain.salondesk.platform.testsupport;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import dev.vaibhavjain.salondesk.platform.auth.AdminBootstrap;
import dev.vaibhavjain.salondesk.salon.SalonSetupService;
import dev.vaibhavjain.salondesk.staff.StaffService;

/**
 * Base class for integration tests: the full app with MockMvc, on the local test database
 * ({@code SALONDESK_TEST_DB_URL}, never the dev database). Call {@link #resetDatabase()} to start
 * a test with empty tables.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestClockConfig.class)
public abstract class PostgresIT {

    /** Tests empty every table, so they only run against a database whose name ends with this. */
    private static final String TEST_DATABASE_SUFFIX = "_test";

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    protected JdbcTemplate jdbc;

    @Autowired
    protected MutableClock clock;

    @Autowired
    private AdminBootstrap adminBootstrap;

    @Autowired
    private SalonSetupService salonSetupService;

    @Autowired
    private StaffService staffService;

    @DynamicPropertySource
    static void registerProperties(DynamicPropertyRegistry registry) {
        // Read from the environment or backend/.env; the login defaults to the app's own login.
        registry.add("spring.datasource.url", () -> "${SALONDESK_TEST_DB_URL}");
        registry.add("spring.datasource.username", () -> "${SALONDESK_TEST_DB_USER:${SALONDESK_DB_USER}}");
        registry.add("spring.datasource.password",
                () -> "${SALONDESK_TEST_DB_PASSWORD:${SALONDESK_DB_PASSWORD}}");
        registry.add("salondesk.admin-email", () -> "admin@salondesk.test");
        registry.add("salondesk.admin-initial-password", () -> "test-admin-password");
        registry.add("salondesk.allowed-origins", () -> "http://localhost:5173");
        registry.add("salondesk.jobs.enabled", () -> "false");
    }

    /** Empty tables plus the platform admin account, like a fresh install, and reset the test clock. */
    protected void resetDatabase() {
        clock.setInstant(TestClockConfig.DEFAULT_NOW);
        truncateAll();
        adminBootstrap.createAdminIfMissing();
    }

    protected TestUsers testUsers() {
        return new TestUsers(mockMvc, jdbc, salonSetupService, staffService);
    }

    /** Empties every application table (keeps Flyway's history table). */
    protected void truncateAll() {
        requireTestDatabase();
        List<String> tables = jdbc.queryForList(
                """
                SELECT tablename FROM pg_tables
                WHERE schemaname = current_schema() AND tablename <> 'flyway_schema_history'
                """,
                String.class);
        if (!tables.isEmpty()) {
            jdbc.execute("TRUNCATE " + String.join(", ", tables) + " CASCADE");
        }
    }

    private void requireTestDatabase() {
        String database = jdbc.queryForObject("SELECT current_database()", String.class);
        if (database == null || !database.endsWith(TEST_DATABASE_SUFFIX)) {
            throw new IllegalStateException("Refusing to empty database '" + database
                    + "': integration tests only run on a database whose name ends with '"
                    + TEST_DATABASE_SUFFIX + "'. Check SALONDESK_TEST_DB_URL.");
        }
    }
}
