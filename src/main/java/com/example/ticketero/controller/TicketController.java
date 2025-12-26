package com.example.ticketero.controller;

import com.example.ticketero.model.dto.request.TicketCreateRequest;
import com.example.ticketero.model.dto.response.QueuePositionResponse;
import com.example.ticketero.model.dto.response.TicketResponse;
import com.example.ticketero.service.TicketService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Controller REST para operaciones públicas de tickets.
 */
@RestController
@RequestMapping("/api/tickets")
@RequiredArgsConstructor
@Slf4j
public class TicketController {

    private final TicketService ticketService;

    /**
     * Crea un nuevo ticket.
     */
    @PostMapping
    public ResponseEntity<TicketResponse> crearTicket(
        @Valid @RequestBody TicketCreateRequest request
    ) {
        log.info("POST /api/tickets - Creando ticket para {}", request.nationalId());
        
        TicketResponse response = ticketService.crearTicket(request);
        
        return ResponseEntity
            .status(HttpStatus.CREATED)
            .body(response);
    }

    /**
     * Obtiene ticket por código de referencia UUID.
     */
    @GetMapping("/{codigoReferencia}")
    public ResponseEntity<TicketResponse> obtenerTicket(
        @PathVariable UUID codigoReferencia
    ) {
        log.info("GET /api/tickets/{}", codigoReferencia);
        
        return ticketService.obtenerTicketPorCodigo(codigoReferencia)
            .map(ResponseEntity::ok)
            .orElse(ResponseEntity.notFound().build());
    }

    /**
     * Consulta posición en cola por número de ticket.
     */
    @GetMapping("/{numero}/position")
    public ResponseEntity<QueuePositionResponse> consultarPosicion(
        @PathVariable String numero
    ) {
        log.info("GET /api/tickets/{}/position", numero);
        
        return ticketService.obtenerTicketPorNumero(numero)
            .map(ticket -> {
                QueuePositionResponse response = new QueuePositionResponse(
                    ticket.numero(),
                    ticket.status(),
                    ticket.positionInQueue(),
                    ticket.estimatedWaitMinutes(),
                    ticket.queueType(),
                    generarMensajePosicion(ticket),
                    LocalDateTime.now()
                );
                return ResponseEntity.ok(response);
            })
            .orElse(ResponseEntity.notFound().build());
    }

    /**
     * Health check endpoint.
     */
    @GetMapping("/health")
    public ResponseEntity<String> health() {
        return ResponseEntity.ok("Ticketero API is running");
    }

    private String generarMensajePosicion(TicketResponse ticket) {
        return switch (ticket.status()) {
            case "EN_ESPERA" -> String.format("Hay %d personas adelante. Tiempo estimado: %d minutos", 
                ticket.positionInQueue() - 1, ticket.estimatedWaitMinutes());
            case "PROXIMO" -> "¡Pronto será tu turno! Acércate a la sucursal.";
            case "ATENDIENDO" -> String.format("Estás siendo atendido en el módulo %d", ticket.assignedModuleNumber());
            case "COMPLETADO" -> "Tu atención ha sido completada";
            default -> "Estado del ticket: " + ticket.status();
        };
    }
}