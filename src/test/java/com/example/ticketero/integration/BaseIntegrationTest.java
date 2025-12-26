package com.example.ticketero.integration;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import io.restassured.RestAssured;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import javax.sql.DataSource;

/**
 * Clase base para tests de integración E2E con TestContainers y WireMock.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers
@ActiveProfiles("test")
public abstract class BaseIntegrationTest {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("ticketero_test")
            .withUsername("test")
            .withPassword("test");

    protected static WireMockServer wireMockServer;

    @LocalServerPort
    protected int port;

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        
        // Configurar WireMock para Telegram
        if (wireMockServer == null) {
            wireMockServer = new WireMockServer(WireMockConfiguration.options().port(8089));
            wireMockServer.start();
        }
        registry.add("telegram.api-url", () -> "http://localhost:8089/bot");
    }

    @BeforeEach
    void setUp() {
        RestAssured.port = port;
        RestAssured.enableLoggingOfRequestAndResponseIfValidationFails();
        
        if (wireMockServer != null) {
            wireMockServer.resetAll();
        }
    }

    @AfterEach
    void tearDown() {
        cleanDatabase();
    }

    /**
     * Limpia la base de datos entre tests manteniendo el orden de FK.
     */
    protected void cleanDatabase() {
        try {
            JdbcTemplate jdbcTemplate = new JdbcTemplate(getDataSource());
            
            // Orden respetando foreign keys
            jdbcTemplate.execute("DELETE FROM mensaje");
            jdbcTemplate.execute("DELETE FROM ticket");
            jdbcTemplate.execute("UPDATE advisor SET assigned_tickets_count = 0, status = 'AVAILABLE'");
            
        } catch (Exception e) {
            // Log error but don't fail test
            System.err.println("Error cleaning database: " + e.getMessage());
        }
    }

    /**
     * Obtiene el DataSource para operaciones de limpieza.
     * Debe ser implementado por las clases hijas que tengan acceso al contexto Spring.
     */
    protected abstract DataSource getDataSource();
}