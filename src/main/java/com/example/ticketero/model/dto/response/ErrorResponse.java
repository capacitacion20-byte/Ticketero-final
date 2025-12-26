package com.example.ticketero.model.dto.response;

import java.time.LocalDateTime;
import java.util.List;

/**
 * DTO de respuesta para manejo consistente de errores.
 */
public record ErrorResponse(
    String message,
    int status,
    LocalDateTime timestamp,
    List<String> errors
) {
    
    public ErrorResponse(String message, int status) {
        this(message, status, LocalDateTime.now(), List.of());
    }
    
    public ErrorResponse(String message, int status, List<String> errors) {
        this(message, status, LocalDateTime.now(), errors);
    }
}