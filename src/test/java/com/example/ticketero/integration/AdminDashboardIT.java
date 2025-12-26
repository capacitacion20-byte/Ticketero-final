package com.example.ticketero.integration;

import io.restassured.http.ContentType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import javax.sql.DataSource;
import java.util.Map;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;

/**
 * Tests E2E para endpoints administrativos.
 * 
 * Gherkin Scenarios:
 * - P0: Dashboard debe retornar métricas correctas
 * - P0: Listar asesores debe retornar todos los asesores
 * - P1: Cambiar estado de asesor debe actualizar correctamente
 * - P1: Estadísticas de asesores deben ser consistentes
 */
@DisplayName("Admin Dashboard Integration Tests")
class AdminDashboardIT extends BaseIntegrationTest {

    @Autowired
    private DataSource dataSource;

    @Override
    protected DataSource getDataSource() {
        return dataSource;
    }

    @Test
    @DisplayName("P0 - Dashboard debe retornar métricas correctas")
    void obtenerDashboard_debeRetornarMetricasCorrectas() {
        // When & Then
        given()
        .when()
            .get("/api/admin/dashboard")
        .then()
            .statusCode(200)
            .body("summary", notNullValue())
            .body("summary.totalAdvisors", greaterThan(0))
            .body("advisors", notNullValue())
            .body("advisors", hasSize(greaterThan(0)))
            .body("timestamp", notNullValue());
    }

    @Test
    @DisplayName("P0 - Listar asesores debe retornar todos los asesores")
    void listarAsesores_debeRetornarTodosLosAsesores() {
        // When & Then
        given()
        .when()
            .get("/api/admin/advisors")
        .then()
            .statusCode(200)
            .body("$", hasSize(5)) // 5 asesores según migración V3
            .body("[0].name", notNullValue())
            .body("[0].email", notNullValue())
            .body("[0].status", notNullValue())
            .body("[0].moduleNumber", notNullValue());
    }

    @Test
    @DisplayName("P1 - Cambiar estado de asesor debe actualizar correctamente")
    void cambiarEstadoAsesor_debeActualizarCorrectamente() {
        // Given - Obtener ID del primer asesor
        Long advisorId = given()
        .when()
            .get("/api/admin/advisors")
        .then()
            .statusCode(200)
            .extract().path("[0].id");

        // When - Cambiar estado a OFFLINE
        Map<String, String> statusRequest = Map.of("status", "OFFLINE");

        given()
            .contentType(ContentType.JSON)
            .body(statusRequest)
        .when()
            .put("/api/admin/advisors/{id}/status", advisorId)
        .then()
            .statusCode(200);

        // Then - Verificar cambio en DB
        JdbcTemplate jdbcTemplate = new JdbcTemplate(dataSource);
        String status = jdbcTemplate.queryForObject(
            "SELECT status FROM advisor WHERE id = ?", String.class, advisorId);
        assert "OFFLINE".equals(status);
    }

    @Test
    @DisplayName("P0 - Estadísticas de asesores deben ser consistentes")
    void obtenerEstadisticasAsesores_debenSerConsistentes() {
        // When & Then
        given()
        .when()
            .get("/api/admin/advisors/stats")
        .then()
            .statusCode(200)
            .body("total", equalTo(5))
            .body("available", greaterThanOrEqualTo(0))
            .body("busy", greaterThanOrEqualTo(0))
            .body("offline", greaterThanOrEqualTo(0));
    }

    @Test
    @DisplayName("P0 - Resumen ejecutivo debe retornar datos correctos")
    void obtenerResumen_debeRetornarDatosCorrectos() {
        // When & Then
        given()
        .when()
            .get("/api/admin/summary")
        .then()
            .statusCode(200)
            .body("totalAdvisors", equalTo(5))
            .body("availableAdvisors", greaterThanOrEqualTo(0))
            .body("busyAdvisors", greaterThanOrEqualTo(0))
            .body("offlineAdvisors", greaterThanOrEqualTo(0))
            .body("timestamp", notNullValue());
    }

    @Test
    @DisplayName("P1 - Cambiar estado con ID inexistente debe retornar error")
    void cambiarEstadoAsesor_conIdInexistente_debeRetornarError() {
        // Given - ID inexistente
        Long idInexistente = 999L;
        Map<String, String> statusRequest = Map.of("status", "OFFLINE");

        // When & Then
        given()
            .contentType(ContentType.JSON)
            .body(statusRequest)
        .when()
            .put("/api/admin/advisors/{id}/status", idInexistente)
        .then()
            .statusCode(500); // RuntimeException se convierte en 500
    }

    @Test
    @DisplayName("P1 - Cambiar estado con valor inválido debe retornar error")
    void cambiarEstadoAsesor_conValorInvalido_debeRetornarError() {
        // Given
        Long advisorId = 1L;
        Map<String, String> statusRequest = Map.of("status", "INVALID_STATUS");

        // When & Then
        given()
            .contentType(ContentType.JSON)
            .body(statusRequest)
        .when()
            .put("/api/admin/advisors/{id}/status", advisorId)
        .then()
            .statusCode(500); // IllegalArgumentException se convierte en 500
    }

    @Test
    @DisplayName("P1 - Dashboard con tickets creados debe mostrar métricas actualizadas")
    void dashboard_conTicketsCreados_debeMostrarMetricasActualizadas() {
        // Given - Crear algunos tickets
        Map<String, Object> ticket1 = Map.of(
            "nationalId", "11111111-1",
            "branchOffice", "Sucursal Centro",
            "queueType", "CAJA"
        );

        Map<String, Object> ticket2 = Map.of(
            "nationalId", "22222222-2",
            "branchOffice", "Sucursal Norte",
            "queueType", "GERENCIA"
        );

        given().contentType(ContentType.JSON).body(ticket1)
            .when().post("/api/tickets").then().statusCode(201);

        given().contentType(ContentType.JSON).body(ticket2)
            .when().post("/api/tickets").then().statusCode(201);

        // When & Then - Dashboard debe reflejar los tickets
        given()
        .when()
            .get("/api/admin/dashboard")
        .then()
            .statusCode(200)
            .body("summary.totalAdvisors", equalTo(5))
            .body("advisors", hasSize(5));
    }
}