package com.example.ticketero.service;

import com.example.ticketero.model.entity.Advisor;
import com.example.ticketero.model.enums.AdvisorStatus;
import com.example.ticketero.repository.AdvisorRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

/**
 * Servicio para gestión de asesores y balanceo de carga.
 */
@Service
@RequiredArgsConstructor
@Slf4j
@Transactional(readOnly = true)
public class AdvisorService {

    private final AdvisorRepository advisorRepository;

    /**
     * Obtiene asesor disponible con menor carga de trabajo.
     */
    public Optional<Advisor> obtenerAsesorDisponible() {
        List<Advisor> asesoresDisponibles = advisorRepository.findAvailableAdvisorsOrderByAssignedTicketsCount();
        
        if (asesoresDisponibles.isEmpty()) {
            log.warn("No hay asesores disponibles");
            return Optional.empty();
        }

        Advisor asesor = asesoresDisponibles.get(0);
        log.info("Asesor disponible seleccionado: {} (carga: {})", asesor.getName(), asesor.getAssignedTicketsCount());
        return Optional.of(asesor);
    }

    /**
     * Cambia estado de un asesor.
     */
    @Transactional
    public void cambiarEstadoAsesor(Long advisorId, AdvisorStatus nuevoEstado) {
        Advisor advisor = advisorRepository.findById(advisorId)
            .orElseThrow(() -> new RuntimeException("Asesor no encontrado: " + advisorId));

        AdvisorStatus estadoAnterior = advisor.getStatus();
        advisor.setStatus(nuevoEstado);
        advisorRepository.save(advisor);

        log.info("Asesor {} cambió de estado {} a {}", advisor.getName(), estadoAnterior, nuevoEstado);
    }

    /**
     * Incrementa contador de tickets asignados.
     */
    @Transactional
    public void incrementarTicketsAsignados(Long advisorId) {
        Advisor advisor = advisorRepository.findById(advisorId)
            .orElseThrow(() -> new RuntimeException("Asesor no encontrado: " + advisorId));

        advisor.setAssignedTicketsCount(advisor.getAssignedTicketsCount() + 1);
        advisor.setStatus(AdvisorStatus.BUSY);
        advisorRepository.save(advisor);

        log.info("Asesor {} ahora tiene {} tickets asignados", advisor.getName(), advisor.getAssignedTicketsCount());
    }

    /**
     * Libera asesor al completar ticket.
     */
    @Transactional
    public void liberarAsesor(Long advisorId) {
        Advisor advisor = advisorRepository.findById(advisorId)
            .orElseThrow(() -> new RuntimeException("Asesor no encontrado: " + advisorId));

        advisor.setStatus(AdvisorStatus.AVAILABLE);
        advisorRepository.save(advisor);

        log.info("Asesor {} liberado y disponible", advisor.getName());
    }

    /**
     * Obtiene todos los asesores.
     */
    public List<Advisor> obtenerTodosLosAsesores() {
        return advisorRepository.findAll();
    }

    /**
     * Obtiene estadísticas de asesores.
     */
    public AdvisorStats obtenerEstadisticas() {
        long disponibles = advisorRepository.countByStatus(AdvisorStatus.AVAILABLE);
        long ocupados = advisorRepository.countByStatus(AdvisorStatus.BUSY);
        long offline = advisorRepository.countByStatus(AdvisorStatus.OFFLINE);
        long total = disponibles + ocupados + offline;

        return new AdvisorStats(total, disponibles, ocupados, offline);
    }

    public record AdvisorStats(long total, long available, long busy, long offline) {}
}