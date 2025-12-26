package com.example.ticketero.exception;

/**
 * Excepción lanzada cuando no se encuentra un ticket solicitado.
 */
public class TicketNotFoundException extends RuntimeException {
    
    public TicketNotFoundException(String message) {
        super(message);
    }
}