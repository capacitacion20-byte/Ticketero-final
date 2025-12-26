package com.example.ticketero.model.enums;

/**
 * Estados posibles de un ticket durante su ciclo de vida.
 */
public enum TicketStatus {
    EN_ESPERA,
    PROXIMO,
    ATENDIENDO,
    COMPLETADO,
    CANCELADO,
    NO_ATENDIDO
}