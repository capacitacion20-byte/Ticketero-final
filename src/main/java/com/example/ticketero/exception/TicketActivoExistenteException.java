package com.example.ticketero.exception;

/**
 * Excepción lanzada cuando un cliente intenta crear un ticket teniendo uno activo.
 */
public class TicketActivoExistenteException extends RuntimeException {
    
    public TicketActivoExistenteException(String message) {
        super(message);
    }
}