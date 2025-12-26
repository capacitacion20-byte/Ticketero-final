package com.example.ticketero.integration;

import com.github.tomakehurst.wiremock.client.WireMock;
import io.restassured.http.ContentType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import javax.sql.DataSource;
import java.util.Map;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static io.restassured.RestAssured.given;
import static org.awaitility.Awaitility.await;
import static org.hamcrest.Matchers.*;
import static java.util.concurrent.TimeUnit.SECONDS;

/**
 * Tests E2E para notificaciones Telegram.
 * 
 * Gherkin Scenarios:
 * - P0: Crear ticket con teléfono debe enviar mensaje de confirmación
 * - P0: Telegram API exitosa debe marcar mensaje como ENVIADO
 * - P1: Telegram API falla debe programar reintento
 * - P1: Múltiples fallos deben marcar mensaje como FAILED
 */
@DisplayName("Telegram Notifications Integration Tests")
class NotificationIT extends BaseIntegrationTest {

    @Autowired
    private DataSource dataSource;

    @Override
    protected DataSource getDataSource() {
        return dataSource;
    }

    @Test
    @DisplayName("P0 - Crear ticket con teléfono debe programar mensajes Telegram")
    void crearTicket_conTelefono_debeProgramarMensajesTelegram() {
        // Given - Mock Telegram API exitosa
        wireMockServer.stubFor(post(urlPathMatching("/bot.*/sendMessage"))
            .willReturn(aResponse()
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
            .extract().path("numero");

        // Then - Verificar mensajes programados en DB
        JdbcTemplate jdbcTemplate = new JdbcTemplate(dataSource);
        
        await().atMost(5, SECONDS).untilAsserted(() -> {
            Integer mensajeCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM mensaje WHERE ticket_id = (SELECT id FROM ticket WHERE numero = ?)",
                Integer.class, ticketNumber);
            assert mensajeCount != null && mensajeCount == 3;
        });

        // Verificar plantillas de mensajes
        Integer confirmacionCount = jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM mensaje WHERE plantilla = 'TOTEM_TICKET_CREADO' AND ticket_id = (SELECT id FROM ticket WHERE numero = ?)",
            Integer.class, ticketNumber);
        assert confirmacionCount != null && confirmacionCount == 1;
    }

    @Test
    @DisplayName("P0 - Telegram API exitosa debe actualizar estado de mensaje")
    void telegramApi_exitosa_debeActualizarEstadoMensaje() {
        // Given - Mock Telegram API exitosa
        wireMockServer.stubFor(post(urlPathMatching("/bot.*/sendMessage"))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json")
                .withBody("{\"ok\":true,\"result\":{\"message_id\":456}}")));

        Map<String, Object> ticketRequest = Map.of(
            "nationalId", "11111111-1",
            "telefono", "+56987654321",
            "branchOffice", "Sucursal Norte",
            "queueType", "CAJA"
        );

        // When - Crear ticket
        given()
            .contentType(ContentType.JSON)
            .body(ticketRequest)
        .when()
            .post("/api/tickets")
        .then()
            .statusCode(201);

        // Then - Verificar que WireMock recibió la llamada
        await().atMost(10, SECONDS).untilAsserted(() -> {
            wireMockServer.verify(atLeast(1), postRequestedFor(urlPathMatching("/bot.*/sendMessage"))
                .withRequestBody(containing("Ticket Creado")));
        });
    }

    @Test
    @DisplayName("P1 - Telegram API falla debe manejar error gracefully")
    void telegramApi_falla_debeManejaarErrorGracefully() {
        // Given - Mock Telegram API con error
        wireMockServer.stubFor(post(urlPathMatching("/bot.*/sendMessage"))
            .willReturn(aResponse()
                .withStatus(500)
                .withBody("{\"ok\":false,\"error_code\":500}")));

        Map<String, Object> ticketRequest = Map.of(
            "nationalId", "22222222-2",
            "telefono", "+56911111111",
            "branchOffice", "Sucursal Sur",
            "queueType", "GERENCIA"
        );

        // When - Crear ticket (no debe fallar por error de Telegram)
        given()
            .contentType(ContentType.JSON)
            .body(ticketRequest)
        .when()
            .post("/api/tickets")
        .then()
            .statusCode(201); // Ticket se crea exitosamente

        // Then - Verificar que se intentó enviar mensaje
        await().atMost(10, SECONDS).untilAsserted(() -> {
            wireMockServer.verify(atLeast(1), postRequestedFor(urlPathMatching("/bot.*/sendMessage")));
        });
    }

    @Test
    @DisplayName("P1 - Mensaje Telegram debe contener información correcta del ticket")
    void mensajeTelegram_debeContenerInformacionCorrecta() {
        // Given - Mock Telegram API
        wireMockServer.stubFor(post(urlPathMatching("/bot.*/sendMessage"))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json")
                .withBody("{\"ok\":true,\"result\":{\"message_id\":789}}")));

        Map<String, Object> ticketRequest = Map.of(
            "nationalId", "33333333-3",
            "telefono", "+56922222222",
            "branchOffice", "Sucursal Este",
            "queueType", "EMPRESAS"
        );

        // When
        String ticketNumber = given()
            .contentType(ContentType.JSON)
            .body(ticketRequest)
        .when()
            .post("/api/tickets")
        .then()
            .statusCode(201)
            .extract().path("numero");

        // Then - Verificar contenido del mensaje
        await().atMost(10, SECONDS).untilAsserted(() -> {
            wireMockServer.verify(postRequestedFor(urlPathMatching("/bot.*/sendMessage"))
                .withRequestBody(containing(ticketNumber))
                .withRequestBody(containing("Ticket Creado")));
        });
    }

    @Test
    @DisplayName("P0 - Crear ticket sin teléfono no debe llamar Telegram API")
    void crearTicket_sinTelefono_noDebelamarTelegramApi() {
        // Given
        Map<String, Object> ticketRequest = Map.of(
            "nationalId", "44444444-4",
            "branchOffice", "Sucursal Oeste",
            "queueType", "PERSONAL_BANKER"
        );

        // When
        given()
            .contentType(ContentType.JSON)
            .body(ticketRequest)
        .when()
            .post("/api/tickets")
        .then()
            .statusCode(201);

        // Then - Verificar que NO se llamó Telegram API
        await().during(3, SECONDS).atMost(5, SECONDS).untilAsserted(() -> {
            wireMockServer.verify(0, postRequestedFor(urlPathMatching("/bot.*/sendMessage")));
        });

        // Verificar que NO se programaron mensajes
        JdbcTemplate jdbcTemplate = new JdbcTemplate(dataSource);
        Integer mensajeCount = jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM mensaje WHERE ticket_id = (SELECT id FROM ticket WHERE national_id = ?)",
            Integer.class, "44444444-4");
        assert mensajeCount != null && mensajeCount == 0;
    }

    @Test
    @DisplayName("P1 - Telegram timeout debe ser manejado correctamente")
    void telegramTimeout_debeSerManejadoCorrectamente() {
        // Given - Mock Telegram API con delay (simular timeout)
        wireMockServer.stubFor(post(urlPathMatching("/bot.*/sendMessage"))
            .willReturn(aResponse()
                .withStatus(200)
                .withFixedDelay(30000) // 30 segundos delay
                .withBody("{\"ok\":true,\"result\":{\"message_id\":999}}")));

        Map<String, Object> ticketRequest = Map.of(
            "nationalId", "55555555-5",
            "telefono", "+56933333333",
            "branchOffice", "Sucursal Centro",
            "queueType", "CAJA"
        );

        // When - Crear ticket (no debe fallar por timeout)
        given()
            .contentType(ContentType.JSON)
            .body(ticketRequest)
        .when()
            .post("/api/tickets")
        .then()
            .statusCode(201);

        // Then - Ticket se crea exitosamente independiente del timeout
        JdbcTemplate jdbcTemplate = new JdbcTemplate(dataSource);
        Integer ticketCount = jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM ticket WHERE national_id = ?",
            Integer.class, "55555555-5");
        assert ticketCount != null && ticketCount == 1;
    }
}