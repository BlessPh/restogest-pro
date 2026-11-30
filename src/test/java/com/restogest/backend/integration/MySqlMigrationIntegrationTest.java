package com.restogest.backend.integration;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE, properties = {
    "restogest.security.jwt-secret=integration-test-secret-with-at-least-32-bytes",
    "restogest.bootstrap.enabled=false",
    "restogest.sync.enabled=false"
})
@Testcontainers(disabledWithoutDocker = true)
class MySqlMigrationIntegrationTest {
    @Container
    static final MySQLContainer MYSQL = new MySQLContainer("mysql:8.4.7")
        .withDatabaseName("restogest_test")
        .withUsername("restogest")
        .withPassword("restogest-test");

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", MYSQL::getJdbcUrl);
        registry.add("spring.datasource.username", MYSQL::getUsername);
        registry.add("spring.datasource.password", MYSQL::getPassword);
    }

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void appliesAllMigrationsIncludingSyncInbox() {
        Integer migrations = jdbc.queryForObject(
            "SELECT COUNT(*) FROM flyway_schema_history WHERE success=1", Integer.class);
        Integer inboxExists = jdbc.queryForObject("""
            SELECT COUNT(*) FROM information_schema.tables
            WHERE table_schema=DATABASE() AND table_name='sync_inbox'
            """, Integer.class);
        Integer retryColumnExists = jdbc.queryForObject("""
            SELECT COUNT(*) FROM information_schema.columns
            WHERE table_schema=DATABASE() AND table_name='sync_outbox' AND column_name='next_attempt_at'
            """, Integer.class);

        assertThat(migrations).isEqualTo(5);
        assertThat(inboxExists).isEqualTo(1);
        assertThat(retryColumnExists).isEqualTo(1);
    }
}
