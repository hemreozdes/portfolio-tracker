package com.hemreozdes.portfoliotracker;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Behaviour proof that Flyway V1 really created the Spring Session tables in PostgreSQL.
 * Why a test: with initialize-schema=never, a missing table would not fail at startup,
 * only on the first HTTP request that creates a session.
 * Same configuration as PortfolioTrackerApplicationTests → Spring reuses the cached context (no extra startup).
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class SessionSchemaMigrationTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    @DisplayName("S0-1 K2: Flyway V1 creates both Spring Session tables")
    void S0_1_K2_flywayV1_createsSpringSessionTables() {
        // PostgreSQL folds unquoted identifiers to lower case, hence the lower-case names
        Integer tableCount = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM information_schema.tables
                WHERE table_schema = 'public'
                  AND table_name IN ('spring_session', 'spring_session_attributes')
                """, Integer.class);

        assertThat(tableCount).isEqualTo(2);
    }
}