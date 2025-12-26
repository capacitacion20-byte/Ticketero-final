package com.example.ticketero.scheduler;

import com.example.ticketero.model.enums.QueueType;
import com.example.ticketero.service.QueueManagementService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Scheduler para procesamiento automático de colas y asignación de tickets.
 * Ejecuta cada 5 segundos para asignación en tiempo real.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class QueueProcessorScheduler {

    private final QueueManagementService queueManagementService;

    /**
     * Procesa asignación automática cada 5 segundos.
     * Implementa RN-002 (prioridad), RN-003 (FIFO), RN-004 (balanceo).
     */
    @Scheduled(fixedRate = 5000) // Cada 5 segundos
    public void procesarAsignacionAutomatica() {
        try {
            log.debug("Ejecutando procesamiento automático de colas");
            queueManagementService.procesarAsignacionAutomatica();
        } catch (Exception e) {
            log.error("Error en procesamiento automático de colas: {}", e.getMessage());
        }
    }

    /**
     * Actualiza posiciones en todas las colas cada 30 segundos.
     * Recalcula posiciones y tiempos estimados según RN-010.
     */
    @Scheduled(fixedRate = 30000) // Cada 30 segundos
    public void actualizarPosicionesEnColas() {
        try {
            log.debug("Actualizando posiciones en todas las colas");
            
            for (QueueType queueType : QueueType.values()) {
                queueManagementService.actualizarPosicionesEnCola(queueType);
            }
            
            log.debug("Posiciones actualizadas en todas las colas");
        } catch (Exception e) {
            log.error("Error actualizando posiciones en colas: {}", e.getMessage());
        }
    }
}