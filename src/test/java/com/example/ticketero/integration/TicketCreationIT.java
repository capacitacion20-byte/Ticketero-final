package com.example.ticketero.integration;

import com.github.tomakehurst.wiremock.client.WireMock;
import io.restassured.RestAssured;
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
 * Tests E2E para creación de tickets.
 * 
 * Gherkin Scenarios:
 * - P0: Crear ticket válido con teléfono → 201 Created + datos correctos en DB
 * - P0: Crear ticket sin teléfono → 201 Created + sin mensajes programados
 * - P1: Crear ticket con datos inválidos → 400 Bad Request
 * - P1: Crear segundo ticket para mismo cliente → 409 Conflict
 */
@DisplayName("Ticket Creation Integration Tests")
class TicketCreationIT extends BaseIntegrationTest {

    @Autowired
    private DataSource dataSource;

    @Override
    protected DataSource getDataSource() {
        return dataSource;
    }

    @Test
    @DisplayName("P0 - Crear ticket válido con teléfono debe retornar 201 y programar mensajes")
    void crearTicket_conTelefonoValido_debeRetornar201YProgramarMensajes() {
        // Given - Mock Telegram API
        wireMockServer.stubFor(WireMock.post(WireMock.urlPathMatching("/bot.*/sendMessage"))
            .willReturn(WireMock.aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json")
                .withBody("{\"ok\":true,\"result\":{\"message_id\":123}}")));

        Map<String, Object> ticketRequest = Map.of(
            "nationalId", "12345678-9",
            "telefono", "+56912345678",
            "branchOffice", "Sucursal Centro",
            "queueType", "PERSONAL_BANKER"
        );

        // When - Crear ticket
        String ticketNumber = given()
            .contentType(ContentType.JSON)
            .body(ticketRequest)
        .when()
            .post("/api/tickets")
        .then()
            .statusCode(201)
            .body("numero", startsWith("P"))
            .body("queueType", equalTo("PERSONAL_BANKER"))
            .body("status", equalTo("EN_ESPERA"))
            .body("positionInQueue", equalTo(1))
            .body("estimatedWaitMinutes", equalTo(15))
            .body("codigoReferencia", notNullValue())
            .extract().path("numero");

        // Then - Verificar datos en DB
        JdbcTemplate jdbcTemplate = new JdbcTemplate(dataSource);
        
        Integer ticketCount = jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM ticket WHERE numero = ? AND national_id = ?",
            Integer.class, ticketNumber, "12345678-9");
        assert ticketCount != null && ticketCount == 1;

        // Verificar mensajes programados
        await().atMost(5, SECONDS).untilAsserted(() -> {
            Integer mensajeCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM mensaje WHERE ticket_id = (SELECT id FROM ticket WHERE numero = ?)",
                Integer.class, ticketNumber);
            assert mensajeCount != null && mensajeCount == 3;
        });
    }

    @Test
    @DisplayName("P0 - Crear ticket sin teléfono debe retornar 201 sin programar mensajes")
    void crearTicket_sinTelefono_debeRetornar201SinProgramarMensajes() {
        // Given
        Map<String, Object> ticketRequest = Map.of(
            "nationalId", "98765432-1",
            "branchOffice", "Sucursal Norte",
            "queueType", "CAJA"
        );

        // When
        String ticketNumber = given()
            .contentType(ContentType.JSON)
            .body(ticketRequest)
        .when()
            .post("/api/tickets")
        .then()
            .statusCode(201)
            .body("numero", startsWith("C"))
            .body("queueType", equalTo("CAJA"))
            .extract().path("numero");

        // Then - Verificar que NO se programaron mensajes
        JdbcTemplate jdbcTemplate = new JdbcTemplate(dataSource);
        
        Integer mensajeCount = jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM mensaje WHERE ticket_id = (SELECT id FROM ticket WHERE numero = ?)",
            Integer.class, ticketNumber);
        assert mensajeCount != null && mensajeCount == 0;
    }

    @Test
    @DisplayName("P1 - Crear ticket con datos inválidos debe retornar 400")
    void crearTicket_conDatosInvalidos_debeRetornar400() {
        // Given - Request con datos inválidos
        Map<String, Object> ticketRequest = Map.of(
            "nationalId", "", // Vacío - inválido
            "telefono", "123", // Formato inválido
            "branchOffice", "",
            "queueType", "INVALID_QUEUE"
        );

        // When & Then
        given()
            .contentType(ContentType.JSON)
            .body(ticketRequest)
        .when()
            .post("/api/tickets")
        .then()
            .statusCode(400)
            .body("message", containsString("validation"));
    }

    @Test
    @DisplayName("P1 - Crear segundo ticket para mismo cliente debe retornar 409")
    void crearTicket_segundoTicketMismoCliente_debeRetornar409() {
        // Given - Crear primer ticket
        Map<String, Object> primerTicket = Map.of(
            "nationalId", "11111111-1",
            "branchOffice", "Sucursal Centro",
            "queueType", "GERENCIA"
        );

        given()
            .contentType(ContentType.JSON)
            .body(primerTicket)
        .when()
            .post("/api/tickets")
        .then()
            .statusCode(201);

        // When - Intentar crear segundo ticket para mismo cliente
        Map<String, Object> segundoTicket = Map.of(
            "nationalId", "11111111-1", // Mismo ID
            "branchOffice", "Sucursal Sur",
            "queueType", "CAJA"
        );

        // Then
        given()
            .contentType(ContentType.JSON)
            .body(segundoTicket)
        .when()
            .post("/api/tickets")
        .then()
            .statusCode(409)
            .body("message", containsString("ticket activo"));
    }

    @Test
    @DisplayName("P0 - Obtener ticket por código debe retornar 200 con datos correctos")
    void obtenerTicket_porCodigoValido_debeRetornar200() {
        // Given - Crear ticket primero
        Map<String, Object> ticketRequest = Map.of(
            "nationalId", "22222222-2",
            "branchOffice", "Sucursal Este",
            "queueType", "EMPRESAS"
        );

        String codigoReferencia = given()
            .contentType(ContentType.JSON)
            .body(ticketRequest)
        .when()
            .post("/api/tickets")
        .then()
            .statusCode(201)
            .extract().path("codigoReferencia");

        // When & Then - Obtener ticket por código
        given()
        .when()
            .get("/api/tickets/{codigo}", codigoReferencia)
        .then()
            .statusCode(200)
            .body("codigoReferencia", equalTo(codigoReferencia))
            .body("queueType", equalTo("EMPRESAS"))
            .body("status", equalTo("EN_ESPERA"));
    }

    @Test
    @DisplayName("P1 - Obtener ticket con código inexistente debe retornar 404")
    void obtenerTicket_porCodigoInexistente_debeRetornar404() {
        // Given - Código UUID inexistente
        String codigoInexistente = "550e8400-e29b-41d4-a716-446655440000";

        // When & Then
        given()
        .when()
            .get("/api/tickets/{codigo}", codigoInexistente)
        .then()
            .statusCode(404);
    }
}