package com.example.ticketero.model.dto.response;

import java.time.LocalDateTime;

/**
 * DTO de respuesta para consulta de posición en cola.
 */
public record QueuePositionResponse(
    String numero,
    String status,
    Integer positionInQueue,
    Integer estimatedWaitMinutes,
    String queueType,
    String message,
    LocalDateTime calculatedAt
) {}