package com.example.demo_pgfe_sample;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.resilience.annotation.EnableResilientMethods;

/**
 * The application. Spring Boot makes the DataSource (spring.datasource.* in application.properties:
 * the PostgreSQL Frontend of ScalarDB Cluster, through PostgreSQL's JDBC driver), a JdbcTemplate on it
 * and a transaction manager for @Transactional. The sample adds no configuration of its own for them.
 * The transaction manager is a JdbcTransactionManager: it turns a failed COMMIT into Spring's
 * DataAccessException, e.g. a conflict (40001) into a TransientDataAccessException, which @Retryable
 * runs again.
 *
 * {@code @EnableResilientMethods} turns on @Retryable on the services. The retry wraps the
 * transaction: each attempt is a new transaction.
 */
@SpringBootApplication
@EnableResilientMethods
public class DemoPgfeSampleApplication {

	public static void main(String[] args) {
		SpringApplication.run(DemoPgfeSampleApplication.class, args);
	}

}
