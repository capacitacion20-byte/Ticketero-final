package com.example.ticketero.model.dto.response;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * DTO de respuesta para dashboard administrativo.
 */
public record DashboardResponse(
    Summary summary,
    List<QueueInfo> queues,
    List<AdvisorInfo> advisors,
    List<Alert> alerts,
    LocalDateTime timestamp
) {
    
    public record Summary(
        int totalActive,
        int totalToday,
        Map<String, Integer> byStatus
    ) {}
    
    public record QueueInfo(
        String queueType,
        int waiting,
        int inProgress,
        int averageWaitMinutes,
        String status
    ) {}
    
    public record AdvisorInfo(
        String name,
        String status,
        List<String> queueTypes,
        Integer moduleNumber,
        String currentTicket,
        Integer assignedTicketsToday
    ) {}
    
    public record Alert(
        String alertType,
        String severity,
        String queueType,
        String message,
        LocalDateTime timestamp
    ) {}
}