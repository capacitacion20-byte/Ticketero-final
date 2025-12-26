package com.example.ticketero.integration;

import io.restassured.http.ContentType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import javax.sql.DataSource;
import java.util.Map;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;

/**
 * Tests E2E para validaciones y manejo de errores.
 * 
 * Gherkin Scenarios:
 * - P1: Request con campos faltantes debe retornar 400
 * - P1: Request con formato inválido debe retornar 400
 * - P1: Endpoints inexistentes deben retornar 404
 * - P1: Métodos HTTP no soportados deben retornar 405
 */
@DisplayName("Validation and Error Handling Integration Tests")
class ValidationIT extends BaseIntegrationTest {

    @Autowired
    private DataSource dataSource;

    @Override
    protected DataSource getDataSource() {
        return dataSource;
    }

    @Test
    @DisplayName("P1 - Request sin nationalId debe retornar 400")
    void crearTicket_sinNationalId_debeRetornar400() {
        // Given - Request sin nationalId
        Map<String, Object> ticketRequest = Map.of(
            "telefono", "+56912345678",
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
            .body("message", containsString("validation"))
            .body("status", equalTo(400))
            .body("timestamp", notNullValue());
    }

    @Test
    @DisplayName("P1 - Request sin branchOffice debe retornar 400")
    void crearTicket_sinBranchOffice_debeRetornar400() {
        // Given
        Map<String, Object> ticketRequest = Map.of(
            "nationalId", "12345678-9",
            "telefono", "+56912345678",
            "queueType", "PERSONAL_BANKER"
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
    @DisplayName("P1 - Request sin queueType debe retornar 400")
    void crearTicket_sinQueueType_debeRetornar400() {
        // Given
        Map<String, Object> ticketRequest = Map.of(
            "nationalId", "12345678-9",
            "telefono", "+56912345678",
            "branchOffice", "Sucursal Centro"
        );

        // When & Then
        given()
            .contentType(ContentType.JSON)
            .body(ticketRequest)
        .when()
            .post("/api/tickets")
        .then()
            .statusCode(400);
    }

    @Test
    @DisplayName("P1 - Request con queueType inválido debe retornar 400")
    void crearTicket_conQueueTypeInvalido_debeRetornar400() {
        // Given
        Map<String, Object> ticketRequest = Map.of(
            "nationalId", "12345678-9",
            "branchOffice", "Sucursal Centro",
            "queueType", "QUEUE_INEXISTENTE"
        );

        // When & Then
        given()
            .contentType(ContentType.JSON)
            .body(ticketRequest)
        .when()
            .post("/api/tickets")
        .then()
            .statusCode(400);
    }

    @Test
    @DisplayName("P1 - Request con teléfono formato inválido debe retornar 400")
    void crearTicket_conTelefonoFormatoInvalido_debeRetornar400() {
        // Given
        Map<String, Object> ticketRequest = Map.of(
            "nationalId", "12345678-9",
            "telefono", "123456789", // Sin +56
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

    @Test
    @DisplayName("P1 - Request con nationalId vacío debe retornar 400")
    void crearTicket_conNationalIdVacio_debeRetornar400() {
        // Given
        Map<String, Object> ticketRequest = Map.of(
            "nationalId", "",
            "branchOffice", "Sucursal Centro",
            "queueType", "GERENCIA"
        );

        // When & Then
        given()
            .contentType(ContentType.JSON)
            .body(ticketRequest)
        .when()
            .post("/api/tickets")
        .then()
            .statusCode(400)
            .body("message", containsString("obligatorio"));
    }

    @Test
    @DisplayName("P1 - Request con branchOffice vacío debe retornar 400")
    void crearTicket_conBranchOfficeVacio_debeRetornar400() {
        // Given
        Map<String, Object> ticketRequest = Map.of(
            "nationalId", "12345678-9",
            "branchOffice", "",
            "queueType", "EMPRESAS"
        );

        // When & Then
        given()
            .contentType(ContentType.JSON)
            .body(ticketRequest)
        .when()
            .post("/api/tickets")
        .then()
            .statusCode(400)
            .body("message", containsString("obligatorio"));
    }

    @Test
    @DisplayName("P1 - Request con Content-Type incorrecto debe retornar 415")
    void crearTicket_conContentTypeIncorrecto_debeRetornar415() {
        // Given
        String ticketRequest = "nationalId=12345678-9&branchOffice=Sucursal&queueType=CAJA";

        // When & Then
        given()
            .contentType("application/x-www-form-urlencoded")
            .body(ticketRequest)
        .when()
            .post("/api/tickets")
        .then()
            .statusCode(415); // Unsupported Media Type
    }

    @Test
    @DisplayName("P1 - Método GET en endpoint POST debe retornar 405")
    void crearTicket_conMetodoGET_debeRetornar405() {
        // When & Then
        given()
        .when()
            .get("/api/tickets")
        .then()
            .statusCode(405); // Method Not Allowed
    }

    @Test
    @DisplayName("P1 - Endpoint inexistente debe retornar 404")
    void endpoint_inexistente_debeRetornar404() {
        // When & Then
        given()
        .when()
            .get("/api/tickets/endpoint-inexistente")
        .then()
            .statusCode(404);
    }

    @Test
    @DisplayName("P1 - Request con JSON malformado debe retornar 400")
    void crearTicket_conJsonMalformado_debeRetornar400() {
        // Given - JSON malformado
        String malformedJson = "{\"nationalId\": \"12345678-9\", \"branchOffice\": }";

        // When & Then
        given()
            .contentType(ContentType.JSON)
            .body(malformedJson)
        .when()
            .post("/api/tickets")
        .then()
            .statusCode(400);
    }

    @Test
    @DisplayName("P1 - Request vacío debe retornar 400")
    void crearTicket_conRequestVacio_debeRetornar400() {
        // When & Then
        given()
            .contentType(ContentType.JSON)
            .body("{}")
        .when()
            .post("/api/tickets")
        .then()
            .statusCode(400);
    }

    @Test
    @DisplayName("P1 - Admin endpoint con ID asesor inexistente debe retornar error")
    void cambiarEstadoAsesor_conIdInexistente_debeRetornarError() {
        // Given
        Long idInexistente = 999L;
        Map<String, String> statusRequest = Map.of("status", "OFFLINE");

        // When & Then
        given()
            .contentType(ContentType.JSON)
            .body(statusRequest)
        .when()
            .put("/api/admin/advisors/{id}/status", idInexistente)
        .then()
            .statusCode(500); // RuntimeException
    }

    @Test
    @DisplayName("P1 - Admin endpoint con status inválido debe retornar error")
    void cambiarEstadoAsesor_conStatusInvalido_debeRetornarError() {
        // Given
        Long advisorId = 1L;
        Map<String, String> statusRequest = Map.of("status", "STATUS_INEXISTENTE");

        // When & Then
        given()
            .contentType(ContentType.JSON)
            .body(statusRequest)
        .when()
            .put("/api/admin/advisors/{id}/status", advisorId)
        .then()
            .statusCode(500); // IllegalArgumentException
    }

    @Test
    @DisplayName("P1 - Request con campos adicionales debe ser ignorado")
    void crearTicket_conCamposAdicionales_debeSerIgnorado() {
        // Given - Request con campos extra
        Map<String, Object> ticketRequest = Map.of(
            "nationalId", "12345678-9",
            "branchOffice", "Sucursal Centro",
            "queueType", "CAJA",
            "campoExtra", "valor",
            "otroExtra", 123
        );

        // When & Then - Debe crear ticket exitosamente ignorando campos extra
        given()
            .contentType(ContentType.JSON)
            .body(ticketRequest)
        .when()
            .post("/api/tickets")
        .then()
            .statusCode(201)
            .body("numero", startsWith("C"))
            .body("queueType", equalTo("CAJA"));
    }
}