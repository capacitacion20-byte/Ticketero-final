package com.example.ticketero.service;

import com.example.ticketero.model.entity.Mensaje;
import com.example.ticketero.model.entity.Ticket;
import com.example.ticketero.repository.MensajeRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * Servicio para coordinar el envío de notificaciones programadas.
 */
@Service
@RequiredArgsConstructor
@Slf4j
@Transactional(readOnly = true)
public class NotificationService {

    private final MensajeRepository mensajeRepository;

    /**
     * Programa los 3 mensajes automáticos para un ticket.
     */
    @Transactional
    public void programarMensajes(Ticket ticket) {
        if (ticket.getTelefono() == null || ticket.getTelefono().isBlank()) {
            log.info("Ticket {} sin teléfono, no se programan mensajes", ticket.getNumero());
            return;
        }

        log.info("Programando mensajes para ticket {}", ticket.getNumero());

        // Mensaje 1: Inmediato (confirmación)
        programarMensaje(ticket, "TOTEM_TICKET_CREADO", LocalDateTime.now());

        // Mensaje 2: Cuando posición <= 3 (se programa dinámicamente)
        programarMensaje(ticket, "TOTEM_PROXIMO_TURNO", LocalDateTime.now().plusMinutes(ticket.getEstimatedWaitMinutes() - 15));

        // Mensaje 3: Al asignar asesor (se programa dinámicamente)
        programarMensaje(ticket, "TOTEM_ES_TU_TURNO", LocalDateTime.now().plusMinutes(ticket.getEstimatedWaitMinutes()));

        log.info("3 mensajes programados para ticket {}", ticket.getNumero());
    }

    private void programarMensaje(Ticket ticket, String plantilla, LocalDateTime fechaProgramada) {
        Mensaje mensaje = Mensaje.builder()
            .ticket(ticket)
            .plantilla(plantilla)
            .estadoEnvio("PENDIENTE")
            .fechaProgramada(fechaProgramada)
            .intentos(0)
            .build();

        mensajeRepository.save(mensaje);
        log.debug("Mensaje {} programado para {}", plantilla, fechaProgramada);
    }
}