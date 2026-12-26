package io.github.omarsherifsayed.tajweed;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * Gives integration tests a real PostgreSQL 18 in Docker (the same major version as production), connected to the
 * application by {@code @ServiceConnection}. Docker must be running.
 *
 * <p><b>One container for the whole test run</b> (the review of 2026-12-01): every Spring context of the tests — they
 * differ where a test points a client at its WireMock server — gets the same database, so Flyway builds it and runs the
 * content imports once, and the later contexts find it ready. Each sync test writes only its own tables.
 */
@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

    /**
     * The one PostgreSQL of the test run; started by the first context that asks for it. Every kept context holds its own
     * pool of ten connections, and there are more than ten contexts: PostgreSQL's usual limit of 100 is too low.
     */
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer(DockerImageName.parse("postgres:18"))
            .withCommand("postgres", "-c", "fsync=off", "-c", "max_connections=300");

    /**
     * The shared PostgreSQL container.
     *
     * @return the PostgreSQL 18 container of the test run
     */
    @Bean
    @ServiceConnection
    PostgreSQLContainer postgresContainer() {
        return POSTGRES;
    }
}
