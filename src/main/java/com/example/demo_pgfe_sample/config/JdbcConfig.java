package com.example.demo_pgfe_sample.config;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import javax.sql.DataSource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Slf4j
@Configuration
public class JdbcConfig {

    // Connects once at start-up and logs what it reached, so that a wrong URL, user or password
    // shows at once rather than on the first request.
    @Bean
    public ApplicationRunner logDatabase(DataSource dataSource) {
        return args -> {
            try (Connection connection = dataSource.getConnection()) {
                DatabaseMetaData meta = connection.getMetaData();
                log.info("connected: {} {} ({})", meta.getDatabaseProductName(),
                    meta.getDatabaseProductVersion(), meta.getURL());
            }
        };
    }
}
