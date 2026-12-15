package com.biovote;

import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
public abstract class AbstractPostgresIntegrationTest {

    private static PostgreSQLContainer<?> postgresContainer;

    @DynamicPropertySource
    static void registerDatasourceProperties(DynamicPropertyRegistry registry) {
        String externalUrl = System.getProperty("test.db.url", System.getenv("TEST_DB_URL"));
        if (externalUrl != null && !externalUrl.isBlank()) {
            String user = System.getProperty("test.db.user",
                    System.getenv("TEST_DB_USER") != null ? System.getenv("TEST_DB_USER") : "biovote");
            String pass = System.getProperty("test.db.password",
                    System.getenv("TEST_DB_PASSWORD") != null ? System.getenv("TEST_DB_PASSWORD") : "biovote");
            registry.add("spring.datasource.url", () -> externalUrl);
            registry.add("spring.datasource.username", () -> user);
            registry.add("spring.datasource.password", () -> pass);
            return;
        }

        if (postgresContainer == null) {
            postgresContainer = new PostgreSQLContainer<>("postgres:16-alpine")
                    .withDatabaseName("biovote_test")
                    .withUsername("biovote")
                    .withPassword("biovote");
            postgresContainer.start();
        }
        registry.add("spring.datasource.url", postgresContainer::getJdbcUrl);
        registry.add("spring.datasource.username", postgresContainer::getUsername);
        registry.add("spring.datasource.password", postgresContainer::getPassword);
    }
}
