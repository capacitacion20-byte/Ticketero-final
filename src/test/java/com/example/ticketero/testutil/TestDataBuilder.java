package com.example.ticketero.testutil;

import com.example.ticketero.model.dto.request.TicketCreateRequest;
import com.example.ticketero.model.entity.Advisor;
import com.example.ticketero.model.entity.Mensaje;
import com.example.ticketero.model.entity.Ticket;
import com.example.ticketero.model.enums.AdvisorStatus;
import com.example.ticketero.model.enums.QueueType;
import com.example.ticketero.model.enums.TicketStatus;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Builder para crear objetos de test reutilizables.
 */
public class TestDataBuilder {

    public static TicketCreateRequest defaultTicketCreateRequest() {
        return new TicketCreateRequest(
            "12345678-9",
            "+56912345678",
            "Sucursal Centro",
            QueueType.PERSONAL_BANKER
        );
    }

    public static Ticket.TicketBuilder defaultTicket() {
        return Ticket.builder()
            .id(1L)
            .codigoReferencia(UUID.randomUUID())
            .numero("P01")
            .nationalId("12345678-9")
            .telefono("+56912345678")
            .branchOffice("Sucursal Centro")
            .queueType(QueueType.PERSONAL_BANKER)
            .status(TicketStatus.EN_ESPERA)
            .positionInQueue(1)
            .estimatedWaitMinutes(15)
            .createdAt(LocalDateTime.now())
            .updatedAt(LocalDateTime.now());
    }

    public static Advisor.AdvisorBuilder defaultAdvisor() {
        return Advisor.builder()
            .id(1L)
            .name("Juan Pérez")
            .email("juan.perez@banco.com")
            .status(AdvisorStatus.AVAILABLE)
            .moduleNumber(1)
            .assignedTicketsCount(0)
            .createdAt(LocalDateTime.now())
            .updatedAt(LocalDateTime.now());
    }

    public static Mensaje.MensajeBuilder defaultMensaje() {
        return Mensaje.builder()
            .id(1L)
            .plantilla("TOTEM_TICKET_CREADO")
            .estadoEnvio("PENDIENTE")
            .fechaProgramada(LocalDateTime.now())
            .intentos(0)
            .createdAt(LocalDateTime.now());
    }
}