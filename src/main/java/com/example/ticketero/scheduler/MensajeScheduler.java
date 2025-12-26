package com.example.ticketero.scheduler;

import com.example.ticketero.model.entity.Mensaje;
import com.example.ticketero.repository.MensajeRepository;
import com.example.ticketero.service.TelegramService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Scheduler para procesamiento automático de mensajes Telegram.
 * Ejecuta cada 60 segundos para procesar mensajes pendientes.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class MensajeScheduler {

    private final MensajeRepository mensajeRepository;
    private final TelegramService telegramService;

    /**
     * Procesa mensajes pendientes cada 60 segundos.
     * Implementa reintentos con backoff exponencial según RN-007 y RN-008.
     */
    @Scheduled(fixedRate = 60000) // Cada 60 segundos
    @Transactional
    public void procesarMensajesPendientes() {
        LocalDateTime ahora = LocalDateTime.now();

        List<Mensaje> mensajesPendientes = mensajeRepository
            .findByEstadoEnvioAndFechaProgramadaLessThanEqual("PENDIENTE", ahora);

        if (mensajesPendientes.isEmpty()) {
            log.debug("No hay mensajes pendientes para procesar");
            return;
        }

        log.info("Procesando {} mensajes pendientes", mensajesPendientes.size());

        for (Mensaje mensaje : mensajesPendientes) {
            try {
                procesarMensaje(mensaje);
            } catch (Exception e) {
                log.error("Error procesando mensaje {}: {}", mensaje.getId(), e.getMessage());
            }
        }
    }

    private void procesarMensaje(Mensaje mensaje) {
        try {
            // Enviar mensaje según plantilla
            String telegramMessageId = switch (mensaje.getPlantilla()) {
                case "TOTEM_TICKET_CREADO" -> telegramService.enviarMensajeTicketCreado(mensaje.getTicket());
                case "TOTEM_PROXIMO_TURNO" -> telegramService.enviarMensajeProximoTurno(mensaje.getTicket());
                case "TOTEM_ES_TU_TURNO" -> telegramService.enviarMensajeEsTuTurno(mensaje.getTicket());
                default -> throw new IllegalArgumentException("Plantilla desconocida: " + mensaje.getPlantilla());
            };
            
            // Marcar como enviado
            mensaje.setEstadoEnvio("ENVIADO");
            mensaje.setFechaEnvio(LocalDateTime.now());
            mensaje.setTelegramMessageId(telegramMessageId);
            mensaje.setIntentos(mensaje.getIntentos() + 1);
            
            mensajeRepository.save(mensaje);
            
            log.info("Mensaje {} enviado exitosamente (plantilla: {})", 
                mensaje.getId(), mensaje.getPlantilla());
            
        } catch (Exception e) {
            // Incrementar intentos
            mensaje.setIntentos(mensaje.getIntentos() + 1);
            
            if (mensaje.getIntentos() >= 4) {
                // Máximo de reintentos alcanzado
                mensaje.setEstadoEnvio("FALLIDO");
                log.error("Mensaje {} falló después de {} intentos: {}", 
                    mensaje.getId(), mensaje.getIntentos(), e.getMessage());
            } else {
                // Programar reintento con backoff exponencial
                int delaySeconds = calcularDelayReintento(mensaje.getIntentos());
                mensaje.setFechaProgramada(LocalDateTime.now().plusSeconds(delaySeconds));
                
                log.warn("Mensaje {} falló (intento {}), reintento en {} segundos", 
                    mensaje.getId(), mensaje.getIntentos(), delaySeconds);
            }
            
            mensajeRepository.save(mensaje);
        }
    }

    /**
     * Calcula delay para reintento según RN-008: backoff exponencial.
     * Intento 1: 30s, Intento 2: 60s, Intento 3: 120s
     */
    private int calcularDelayReintento(int intento) {
        return switch (intento) {
            case 1 -> 30;   // 30 segundos
            case 2 -> 60;   // 60 segundos
            case 3 -> 120;  // 120 segundos
            default -> 120; // Máximo 120 segundos
        };
    }
}