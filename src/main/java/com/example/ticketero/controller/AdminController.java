package com.example.ticketero.controller;

import com.example.ticketero.model.dto.response.DashboardResponse;
import com.example.ticketero.model.entity.Advisor;
import com.example.ticketero.model.enums.AdvisorStatus;
import com.example.ticketero.service.AdvisorService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Controller REST para operaciones administrativas.
 */
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
@Slf4j
public class AdminController {

    private final AdvisorService advisorService;

    /**
     * Dashboard completo con métricas en tiempo real.
     */
    @GetMapping("/dashboard")
    public ResponseEntity<DashboardResponse> obtenerDashboard() {
        log.info("GET /api/admin/dashboard");
        
        // Obtener estadísticas de asesores
        AdvisorService.AdvisorStats stats = advisorService.obtenerEstadisticas();
        
        // Crear resumen básico
        DashboardResponse.Summary summary = new DashboardResponse.Summary(
            (int) stats.total(),
            (int) stats.total(),
            Map.of(
                "AVAILABLE", (int) stats.available(),
                "BUSY", (int) stats.busy(),
                "OFFLINE", (int) stats.offline()
            )
        );

        // Obtener información de asesores
        List<DashboardResponse.AdvisorInfo> advisorInfos = advisorService.obtenerTodosLosAsesores()
            .stream()
            .map(advisor -> new DashboardResponse.AdvisorInfo(
                advisor.getName(),
                advisor.getStatus().name(),
                List.of("CAJA", "PERSONAL_BANKER"), // Simplificado
                advisor.getModuleNumber(),
                null, // currentTicket - simplificado
                advisor.getAssignedTicketsCount()
            ))
            .toList();

        DashboardResponse response = new DashboardResponse(
            summary,
            List.of(), // queues - simplificado
            advisorInfos,
            List.of(), // alerts - simplificado
            LocalDateTime.now()
        );

        return ResponseEntity.ok(response);
    }

    /**
     * Lista todos los asesores.
     */
    @GetMapping("/advisors")
    public ResponseEntity<List<Advisor>> listarAsesores() {
        log.info("GET /api/admin/advisors");
        
        List<Advisor> asesores = advisorService.obtenerTodosLosAsesores();
        return ResponseEntity.ok(asesores);
    }

    /**
     * Cambia estado de un asesor.
     */
    @PutMapping("/advisors/{id}/status")
    public ResponseEntity<Void> cambiarEstadoAsesor(
        @PathVariable Long id,
        @RequestBody Map<String, String> request
    ) {
        log.info("PUT /api/admin/advisors/{}/status", id);
        
        String nuevoEstado = request.get("status");
        AdvisorStatus status = AdvisorStatus.valueOf(nuevoEstado);
        
        advisorService.cambiarEstadoAsesor(id, status);
        
        return ResponseEntity.ok().build();
    }

    /**
     * Estadísticas de asesores.
     */
    @GetMapping("/advisors/stats")
    public ResponseEntity<AdvisorService.AdvisorStats> obtenerEstadisticasAsesores() {
        log.info("GET /api/admin/advisors/stats");
        
        AdvisorService.AdvisorStats stats = advisorService.obtenerEstadisticas();
        return ResponseEntity.ok(stats);
    }

    /**
     * Resumen ejecutivo.
     */
    @GetMapping("/summary")
    public ResponseEntity<Map<String, Object>> obtenerResumen() {
        log.info("GET /api/admin/summary");
        
        AdvisorService.AdvisorStats stats = advisorService.obtenerEstadisticas();
        
        Map<String, Object> resumen = Map.of(
            "totalAdvisors", stats.total(),
            "availableAdvisors", stats.available(),
            "busyAdvisors", stats.busy(),
            "offlineAdvisors", stats.offline(),
            "timestamp", LocalDateTime.now()
        );
        
        return ResponseEntity.ok(resumen);
    }
}