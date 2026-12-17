package com.intellistock.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;

/**
 * Safely ensures MySQL's forecast_results.daily_predictions_json uses LONGTEXT
 * if an earlier Hibernate ddl-auto=update run created it as TINYTEXT (255 bytes).
 * Leaves H2 test databases and existing data completely untouched.
 */
@Component
public class MySqlColumnFixRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(MySqlColumnFixRunner.class);

    private final DataSource dataSource;
    private final JdbcTemplate jdbcTemplate;

    public MySqlColumnFixRunner(DataSource dataSource, JdbcTemplate jdbcTemplate) {
        this.dataSource = dataSource;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void run(ApplicationArguments args) {
        try (Connection conn = dataSource.getConnection()) {
            String productName = conn.getMetaData().getDatabaseProductName();
            if (productName == null || !productName.toLowerCase().contains("mysql")) {
                return;
            }
            String dataType = jdbcTemplate.query(
                "SELECT DATA_TYPE FROM information_schema.COLUMNS " +
                "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'forecast_results' AND COLUMN_NAME = 'daily_predictions_json'",
                rs -> rs.next() ? rs.getString(1) : null
            );
            if (dataType != null && !"longtext".equalsIgnoreCase(dataType)) {
                log.info("Upgrading forecast_results.daily_predictions_json from {} to LONGTEXT", dataType);
                jdbcTemplate.execute("ALTER TABLE forecast_results MODIFY COLUMN daily_predictions_json LONGTEXT NULL");
            }
        } catch (Exception ex) {
            log.warn("Skipped MySQL column type verification: {}", ex.getMessage());
        }
    }
}
