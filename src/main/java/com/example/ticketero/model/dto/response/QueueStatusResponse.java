package com.example.ticketero.model.dto.response;

import java.time.LocalDateTime;
import java.util.List;

/**
 * DTO de respuesta para estado detallado de una cola.
 */
public record QueueStatusResponse(
    String queueType,
    String displayName,
    Configuration configuration,
    CurrentState currentState,
    AdvisorsSummary advisors,
    List<Alert> alerts,
    LocalDateTime timestamp
) {
    
    public record Configuration(
        int averageWaitMinutes,
        int priority,
        String prefix
    ) {}
    
    public record CurrentState(
        int totalTickets,
        int ticketsWaiting,
        int ticketsInProgress,
        int ticketsProximo,
        int oldestTicketWaitMinutes
    ) {}
    
    public record AdvisorsSummary(
        int available,
        int busy,
        int offline,
        int total
    ) {}
    
    public record Alert(
        String type,
        String message,
        String severity
    ) {}
}