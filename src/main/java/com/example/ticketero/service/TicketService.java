package com.example.ticketero.service;

import com.example.ticketero.exception.TicketActivoExistenteException;
import com.example.ticketero.model.dto.request.TicketCreateRequest;
import com.example.ticketero.model.dto.response.TicketResponse;
import com.example.ticketero.model.entity.Ticket;
import com.example.ticketero.model.enums.QueueType;
import com.example.ticketero.model.enums.TicketStatus;
import com.example.ticketero.repository.TicketRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Servicio principal para gestión de tickets.
 */
@Service
@RequiredArgsConstructor
@Slf4j
@Transactional(readOnly = true)
public class TicketService {

    private final TicketRepository ticketRepository;
    private final NotificationService notificationService;

    /**
     * Crea un nuevo ticket aplicando reglas de negocio.
     */
    @Transactional
    public TicketResponse crearTicket(TicketCreateRequest request) {
        log.info("Creando ticket para nationalId: {}", request.nationalId());

        // RN-001: Validar ticket activo existente
        validarTicketActivoExistente(request.nationalId());

        // Generar número según RN-005, RN-006
        String numero = generarNumeroTicket(request.queueType());

        // Calcular posición según RN-010
        int posicion = calcularPosicionEnCola(request.queueType());
        int tiempoEstimado = calcularTiempoEstimado(posicion, request.queueType());

        // Crear y guardar ticket
        Ticket ticket = Ticket.builder()
            .nationalId(request.nationalId())
            .telefono(request.telefono())
            .branchOffice(request.branchOffice())
            .queueType(request.queueType())
            .status(TicketStatus.EN_ESPERA)
            .positionInQueue(posicion)
            .estimatedWaitMinutes(tiempoEstimado)
            .numero(numero)
            .build();

        ticket = ticketRepository.save(ticket);

        // Programar mensajes si hay teléfono
        if (request.telefono() != null && !request.telefono().isBlank()) {
            notificationService.programarMensajes(ticket);
        }

        log.info("Ticket creado: {}", ticket.getNumero());
        return toResponse(ticket);
    }

    /**
     * Obtiene ticket por código de referencia UUID.
     */
    public Optional<TicketResponse> obtenerTicketPorCodigo(UUID codigoReferencia) {
        return ticketRepository.findByCodigoReferencia(codigoReferencia)
            .map(this::toResponse);
    }

    /**
     * Obtiene ticket por número.
     */
    public Optional<TicketResponse> obtenerTicketPorNumero(String numero) {
        return ticketRepository.findByNumero(numero)
            .map(this::toResponse);
    }

    private void validarTicketActivoExistente(String nationalId) {
        List<TicketStatus> estadosActivos = List.of(
            TicketStatus.EN_ESPERA, 
            TicketStatus.PROXIMO, 
            TicketStatus.ATENDIENDO
        );
        
        ticketRepository.findByNationalIdAndStatusIn(nationalId, estadosActivos)
            .ifPresent(t -> {
                throw new TicketActivoExistenteException(
                    "Ya tienes un ticket activo: " + t.getNumero()
                );
            });
    }

    private String generarNumeroTicket(QueueType queueType) {
        // Obtener prefijo según RN-006
        String prefijo = switch (queueType) {
            case CAJA -> "C";
            case PERSONAL_BANKER -> "P";
            case EMPRESAS -> "E";
            case GERENCIA -> "G";
        };

        // Contar tickets del día para secuencial
        long count = ticketRepository.countByQueueTypeAndStatus(queueType, TicketStatus.EN_ESPERA) +
                    ticketRepository.countByQueueTypeAndStatus(queueType, TicketStatus.PROXIMO) +
                    ticketRepository.countByQueueTypeAndStatus(queueType, TicketStatus.ATENDIENDO) +
                    ticketRepository.countByQueueTypeAndStatus(queueType, TicketStatus.COMPLETADO) + 1;

        return String.format("%s%02d", prefijo, count % 100);
    }

    private int calcularPosicionEnCola(QueueType queueType) {
        List<TicketStatus> estadosEnCola = List.of(TicketStatus.EN_ESPERA, TicketStatus.PROXIMO, TicketStatus.ATENDIENDO);
        return (int) ticketRepository.countByQueueTypeAndStatusInAndCreatedAtBefore(
            queueType, estadosEnCola, LocalDateTime.now()
        ) + 1;
    }

    private int calcularTiempoEstimado(int posicion, QueueType queueType) {
        return posicion * queueType.getAvgTimeMinutes();
    }

    private TicketResponse toResponse(Ticket ticket) {
        return new TicketResponse(
            ticket.getCodigoReferencia(),
            ticket.getNumero(),
            ticket.getQueueType().name(),
            ticket.getStatus().name(),
            ticket.getPositionInQueue(),
            ticket.getEstimatedWaitMinutes(),
            ticket.getCreatedAt(),
            ticket.getAssignedAdvisor() != null ? ticket.getAssignedAdvisor().getName() : null,
            ticket.getAssignedModuleNumber()
        );
    }
}