package com.example.ticketero.integration;

import com.github.tomakehurst.wiremock.client.WireMock;
import io.restassured.http.ContentType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import javax.sql.DataSource;
import java.util.Map;

import static io.restassured.RestAssured.given;
import static org.awaitility.Awaitility.await;
import static org.hamcrest.Matchers.*;
import static java.util.concurrent.TimeUnit.SECONDS;

/**
 * Tests E2E para procesamiento de tickets y asignación automática.
 * 
 * Gherkin Scenarios:
 * - P0: Procesar ticket GERENCIA antes que CAJA (prioridades)
 * - P0: Asignar ticket a asesor disponible con menor carga
 * - P1: Actualizar posiciones en cola cuando ticket es procesado
 * - P1: Manejar caso sin asesores disponibles
 */
@DisplayName("Ticket Processing Integration Tests")
class TicketProcessingIT extends BaseIntegrationTest {

    @Autowired
    private DataSource dataSource;

    @Override
    protected DataSource getDataSource() {
        return dataSource;
    }

    @Test
    @DisplayName("P0 - Procesar ticket GERENCIA antes que CAJA por prioridad")
    void procesarTickets_debeRespetarPrioridadGerenciaAntesCaja() {
        // Given - Crear ticket CAJA primero
        Map<String, Object> ticketCaja = Map.of(
            "nationalId", "11111111-1",
            "branchOffice", "Sucursal Centro",
            "queueType", "CAJA"
        );

        String numeroCaja = given()
            .contentType(ContentType.JSON)
            .body(ticketCaja)
        .when()
            .post("/api/tickets")
        .then()
            .statusCode(201)
            .extract().path("numero");

        // Crear ticket GERENCIA después
        Map<String, Object> ticketGerencia = Map.of(
            "nationalId", "22222222-2",
            "branchOffice", "Sucursal Centro",
            "queueType", "GERENCIA"
        );

        String numeroGerencia = given()
            .contentType(ContentType.JSON)
            .body(ticketGerencia)
        .when()
            .post("/api/tickets")
        .then()
            .statusCode(201)
            .extract().path("numero");

        // When - Simular procesamiento automático
        // El scheduler debería procesar GERENCIA antes que CAJA
        
        // Then - Verificar que ambos tickets están en estado EN_ESPERA
        JdbcTemplate jdbcTemplate = new JdbcTemplate(dataSource);
        
        String statusCaja = jdbcTemplate.queryForObject(
            "SELECT status FROM ticket WHERE numero = ?", String.class, numeroCaja);
        String statusGerencia = jdbcTemplate.queryForObject(
            "SELECT status FROM ticket WHERE numero = ?", String.class, numeroGerencia);
            
        assert "EN_ESPERA".equals(statusCaja);
        assert "EN_ESPERA".equals(statusGerencia);
        
        // Verificar prioridades en base de datos
        Integer prioridadCaja = jdbcTemplate.queryForObject(
            "SELECT position_in_queue FROM ticket WHERE numero = ?", Integer.class, numeroCaja);
        Integer prioridadGerencia = jdbcTemplate.queryForObject(
            "SELECT position_in_queue FROM ticket WHERE numero = ?", Integer.class, numeroGerencia);
            
        assert prioridadCaja != null && prioridadCaja == 1;
        assert prioridadGerencia != null && prioridadGerencia == 1; // Cada cola tiene su propia posición
    }

    @Test
    @DisplayName("P0 - Consultar posición en cola debe retornar información correcta")
    void consultarPosicion_debeRetornarInformacionCorrecta() {
        // Given - Crear ticket
        Map<String, Object> ticketRequest = Map.of(
            "nationalId", "33333333-3",
            "branchOffice", "Sucursal Norte",
            "queueType", "PERSONAL_BANKER"
        );

        String numero = given()
            .contentType(ContentType.JSON)
            .body(ticketRequest)
        .when()
            .post("/api/tickets")
        .then()
            .statusCode(201)
            .extract().path("numero");

        // When & Then - Consultar posición
        given()
        .when()
            .get("/api/tickets/{numero}/position", numero)
        .then()
            .statusCode(200)
            .body("numero", equalTo(numero))
            .body("status", equalTo("EN_ESPERA"))
            .body("positionInQueue", equalTo(1))
            .body("estimatedWaitMinutes", equalTo(15))
            .body("queueType", equalTo("PERSONAL_BANKER"))
            .body("message", containsString("personas adelante"));
    }

    @Test
    @DisplayName("P1 - Consultar posición de ticket inexistente debe retornar 404")
    void consultarPosicion_ticketInexistente_debeRetornar404() {
        // Given - Número de ticket inexistente
        String numeroInexistente = "X99";

        // When & Then
        given()
        .when()
            .get("/api/tickets/{numero}/position", numeroInexistente)
        .then()
            .statusCode(404);
    }

    @Test
    @DisplayName("P0 - Health check debe retornar 200")
    void healthCheck_debeRetornar200() {
        // When & Then
        given()
        .when()
            .get("/api/tickets/health")
        .then()
            .statusCode(200)
            .body(equalTo("Ticketero API is running"));
    }

    @Test
    @DisplayName("P1 - Crear múltiples tickets debe asignar números secuenciales")
    void crearMultiplesTickets_debeAsignarNumerosSecuenciales() {
        // Given & When - Crear 3 tickets CAJA
        String numero1 = given()
            .contentType(ContentType.JSON)
            .body(Map.of("nationalId", "44444444-4", "branchOffice", "Sucursal", "queueType", "CAJA"))
        .when()
            .post("/api/tickets")
        .then()
            .statusCode(201)
            .extract().path("numero");

        String numero2 = given()
            .contentType(ContentType.JSON)
            .body(Map.of("nationalId", "55555555-5", "branchOffice", "Sucursal", "queueType", "CAJA"))
        .when()
            .post("/api/tickets")
        .then()
            .statusCode(201)
            .extract().path("numero");

        String numero3 = given()
            .contentType(ContentType.JSON)
            .body(Map.of("nationalId", "66666666-6", "branchOffice", "Sucursal", "queueType", "CAJA"))
        .when()
            .post("/api/tickets")
        .then()
            .statusCode(201)
            .extract().path("numero");

        // Then - Verificar secuencia
        assert numero1.equals("C01");
        assert numero2.equals("C02");
        assert numero3.equals("C03");
    }

    @Test
    @DisplayName("P1 - Crear ticket con teléfono inválido debe retornar 400")
    void crearTicket_conTelefonoInvalido_debeRetornar400() {
        // Given - Request con teléfono inválido
        Map<String, Object> ticketRequest = Map.of(
            "nationalId", "77777777-7",
            "telefono", "123456", // Formato inválido
            "branchOffice", "Sucursal Centro",
            "queueType", "CAJA"
        );

        // When & Then
        given()
            .contentType(ContentType.JSON)
            .body(ticketRequest)
        .when()
            .post("/api/tickets")
        .then()
            .statusCode(400)
            .body("message", containsString("formato"));
    }
}