package com.example.ticketero.service;

import com.example.ticketero.model.entity.Advisor;
import com.example.ticketero.model.entity.Ticket;
import com.example.ticketero.model.enums.QueueType;
import com.example.ticketero.model.enums.TicketStatus;
import com.example.ticketero.repository.TicketRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/**
 * Servicio para gestión automática de colas y asignación de tickets.
 */
@Service
@RequiredArgsConstructor
@Slf4j
@Transactional(readOnly = true)
public class QueueManagementService {

    private final TicketRepository ticketRepository;
    private final AdvisorService advisorService;
    private final TelegramService telegramService;

    /**
     * Procesa asignación automática de tickets según prioridades RN-002, RN-003, RN-004.
     */
    @Transactional
    public void procesarAsignacionAutomatica() {
        Optional<Advisor> advisorDisponible = advisorService.obtenerAsesorDisponible();
        
        if (advisorDisponible.isEmpty()) {
            log.debug("No hay asesores disponibles para asignación");
            return;
        }

        Optional<Ticket> ticketParaAsignar = obtenerSiguienteTicketPorPrioridad();
        
        if (ticketParaAsignar.isEmpty()) {
            log.debug("No hay tickets pendientes para asignar");
            return;
        }

        asignarTicketAasesor(ticketParaAsignar.get(), advisorDisponible.get());
    }

    /**
     * Obtiene siguiente ticket aplicando RN-002 (prioridad) y RN-003 (FIFO).
     */
    private Optional<Ticket> obtenerSiguienteTicketPorPrioridad() {
        // Orden de prioridad según RN-002: GERENCIA(4) > EMPRESAS(3) > PERSONAL_BANKER(2) > CAJA(1)
        List<QueueType> prioridadColas = Arrays.asList(
            QueueType.GERENCIA,
            QueueType.EMPRESAS, 
            QueueType.PERSONAL_BANKER,
            QueueType.CAJA
        );

        for (QueueType queueType : prioridadColas) {
            List<Ticket> ticketsEnCola = ticketRepository
                .findByStatusAndQueueTypeOrderByCreatedAtAsc(TicketStatus.EN_ESPERA, queueType);
            
            if (!ticketsEnCola.isEmpty()) {
                Ticket ticket = ticketsEnCola.get(0); // Primero en FIFO
                log.info("Ticket seleccionado para asignación: {} (cola: {}, prioridad: {})", 
                    ticket.getNumero(), queueType, queueType.getPriority());
                return Optional.of(ticket);
            }
        }

        return Optional.empty();
    }

    /**
     * Asigna ticket a asesor aplicando RN-004 (balanceo de carga).
     */
    private void asignarTicketAasesor(Ticket ticket, Advisor advisor) {
        log.info("Asignando ticket {} a asesor {} (módulo {})", 
            ticket.getNumero(), advisor.getName(), advisor.getModuleNumber());

        // Actualizar ticket
        ticket.setStatus(TicketStatus.ATENDIENDO);
        ticket.setAssignedAdvisor(advisor);
        ticket.setAssignedModuleNumber(advisor.getModuleNumber());
        
        ticketRepository.save(ticket);

        // Actualizar asesor
        advisorService.incrementarTicketsAsignados(advisor.getId());

        // Enviar notificación al cliente
        try {
            if (ticket.getTelefono() != null && !ticket.getTelefono().isBlank()) {
                telegramService.enviarMensajeEsTuTurno(ticket);
            }
        } catch (Exception e) {
            log.error("Error enviando notificación de asignación para ticket {}: {}", 
                ticket.getNumero(), e.getMessage());
        }

        log.info("Ticket {} asignado exitosamente a asesor {}", 
            ticket.getNumero(), advisor.getName());
    }

    /**
     * Actualiza posiciones en cola cuando un ticket cambia de estado.
     */
    @Transactional
    public void actualizarPosicionesEnCola(QueueType queueType) {
        List<Ticket> ticketsEnEspera = ticketRepository
            .findByStatusAndQueueTypeOrderByCreatedAtAsc(TicketStatus.EN_ESPERA, queueType);

        for (int i = 0; i < ticketsEnEspera.size(); i++) {
            Ticket ticket = ticketsEnEspera.get(i);
            int nuevaPosicion = i + 1;
            
            if (!Integer.valueOf(nuevaPosicion).equals(ticket.getPositionInQueue())) {
                ticket.setPositionInQueue(nuevaPosicion);
                ticket.setEstimatedWaitMinutes(nuevaPosicion * queueType.getAvgTimeMinutes());
                
                // Cambiar a PROXIMO si posición <= 3 según RN-012
                if (nuevaPosicion <= 3 && ticket.getStatus() == TicketStatus.EN_ESPERA) {
                    ticket.setStatus(TicketStatus.PROXIMO);
                    log.info("Ticket {} cambió a estado PROXIMO (posición {})", 
                        ticket.getNumero(), nuevaPosicion);
                }
                
                ticketRepository.save(ticket);
            }
        }

        log.debug("Posiciones actualizadas para cola {}: {} tickets", queueType, ticketsEnEspera.size());
    }
}