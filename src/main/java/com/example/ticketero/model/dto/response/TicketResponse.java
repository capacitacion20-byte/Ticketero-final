package com.example.ticketero.model.dto.response;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * DTO de respuesta para información de ticket.
 */
public record TicketResponse(
    UUID codigoReferencia,
    String numero,
    String queueType,
    String status,
    Integer positionInQueue,
    Integer estimatedWaitMinutes,
    LocalDateTime createdAt,
    String assignedAdvisor,
    Integer assignedModuleNumber
) {}