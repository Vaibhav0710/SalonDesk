package dev.vaibhavjain.salondesk.platform.testsupport;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Base class for integration tests: the full app with MockMvc, on one real Postgres container
 * shared by all test classes. Call {@link #truncateAll()} to start a test with empty tables.
 */
@SpringBootTest
@AutoConfigureMockMvc
public abstract class PostgresIT {

    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:16-alpine");

    static {
        POSTGRES.start();
    }

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    protected JdbcTemplate jdbc;

    @DynamicPropertySource
    static void registerProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("salondesk.admin-email", () -> "admin@salondesk.test");
        registry.add("salondesk.admin-initial-password", () -> "test-admin-password");
        registry.add("salondesk.allowed-origins", () -> "http://localhost:5173");
    }

    /** Empties every application table (keeps Flyway's history table). */
    protected void truncateAll() {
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
}
