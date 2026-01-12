package org.hotel.config;

import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.sql.init.dependency.DependsOnDatabaseInitialization;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;

@Configuration
@DependsOnDatabaseInitialization
public class H2IdentityResyncConfig {

    @Bean
    ApplicationRunner resyncIdentities(JdbcTemplate jdbc) {
        return args -> {
            restartIdentity(jdbc, "HOTELS", "ID");
            restartIdentity(jdbc, "ROOMS", "ID");
            // если есть другие таблицы с identity + data.sql — добавь сюда
        };
    }

    private void restartIdentity(JdbcTemplate jdbc, String table, String idColumn) {
        Long maxId = jdbc.queryForObject(
                "SELECT COALESCE(MAX(" + idColumn + "), 0) FROM " + table,
                Long.class
        );
        long next = (maxId == null ? 1L : maxId + 1L);

        // H2: RESTART WITH принимает только константу (не SELECT), поэтому подставляем число
        jdbc.execute("ALTER TABLE " + table + " ALTER COLUMN " + idColumn + " RESTART WITH " + next);
    }
}
