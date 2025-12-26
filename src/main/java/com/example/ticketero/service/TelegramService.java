package com.example.ticketero.service;

import com.example.ticketero.model.entity.Ticket;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Servicio para envío de mensajes vía Telegram Bot API.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class TelegramService {

    @Value("${telegram.bot-token}")
    private String botToken;

    @Value("${telegram.api-url}")
    private String apiUrl;

    /**
     * Envía mensaje de confirmación de ticket creado.
     */
    public String enviarMensajeTicketCreado(Ticket ticket) {
        String mensaje = """
            ✅ <b>Ticket Creado</b>
            
            Tu número de turno: <b>%s</b>
            Posición en cola: <b>#%d</b>
            Tiempo estimado: <b>%d minutos</b>
            
            Te notificaremos cuando estés próximo.
            """.formatted(ticket.getNumero(), ticket.getPositionInQueue(), ticket.getEstimatedWaitMinutes());

        return enviarMensaje(ticket.getTelefono(), mensaje);
    }

    /**
     * Envía mensaje de pre-aviso (próximo turno).
     */
    public String enviarMensajeProximoTurno(Ticket ticket) {
        String mensaje = """
            ⏰ <b>¡Pronto será tu turno!</b>
            
            Turno: <b>%s</b>
            Faltan aproximadamente 3 turnos.
            
            Por favor, acércate a la sucursal.
            """.formatted(ticket.getNumero());

        return enviarMensaje(ticket.getTelefono(), mensaje);
    }

    /**
     * Envía mensaje de turno activo.
     */
    public String enviarMensajeEsTuTurno(Ticket ticket) {
        String mensaje = """
            🔔 <b>¡ES TU TURNO %s!</b>
            
            Dirígete al módulo: <b>%d</b>
            Asesor: <b>%s</b>
            """.formatted(
                ticket.getNumero(),
                ticket.getAssignedModuleNumber(),
                ticket.getAssignedAdvisor().getName()
            );

        return enviarMensaje(ticket.getTelefono(), mensaje);
    }

    /**
     * Método genérico para envío de mensajes.
     */
    private String enviarMensaje(String telefono, String mensaje) {
        try {
            // Simulación de envío - en implementación real usaría RestTemplate
            log.info("Enviando mensaje Telegram a {}: {}", telefono, mensaje);
            
            // Simular ID de mensaje de Telegram
            String telegramMessageId = "msg_" + System.currentTimeMillis();
            
            log.info("Mensaje enviado exitosamente. ID: {}", telegramMessageId);
            return telegramMessageId;
            
        } catch (Exception e) {
            log.error("Error enviando mensaje Telegram a {}: {}", telefono, e.getMessage());
            throw new RuntimeException("Error enviando mensaje Telegram", e);
        }
    }
}