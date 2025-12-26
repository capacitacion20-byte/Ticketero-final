package com.example.ticketero.service;

import com.example.ticketero.model.entity.Advisor;
import com.example.ticketero.model.entity.Ticket;
import com.example.ticketero.model.enums.QueueType;
import com.example.ticketero.model.enums.TicketStatus;
import com.example.ticketero.repository.TicketRepository;
import com.example.ticketero.testutil.TestDataBuilder;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("QueueManagementService Tests")
class QueueManagementServiceTest {

    @Mock
    private TicketRepository ticketRepository;

    @Mock
    private AdvisorService advisorService;

    @Mock
    private TelegramService telegramService;

    @InjectMocks
    private QueueManagementService queueManagementService;

    @Test
    @DisplayName("procesarAsignacionAutomatica - con asesor disponible y ticket pendiente - debe asignar ticket")
    void procesarAsignacionAutomatica_conAsesorDisponibleYTicketPendiente_debeAsignarTicket() {
        // Given
        Advisor advisor = TestDataBuilder.defaultAdvisor().build();
        Ticket ticket = TestDataBuilder.defaultTicket()
            .queueType(QueueType.GERENCIA)
            .status(TicketStatus.EN_ESPERA)
            .build();

        when(advisorService.obtenerAsesorDisponible()).thenReturn(Optional.of(advisor));
        when(ticketRepository.findByStatusAndQueueTypeOrderByCreatedAtAsc(TicketStatus.EN_ESPERA, QueueType.GERENCIA))
            .thenReturn(List.of(ticket));
        when(ticketRepository.findByStatusAndQueueTypeOrderByCreatedAtAsc(TicketStatus.EN_ESPERA, QueueType.EMPRESAS))
            .thenReturn(List.of());
        when(ticketRepository.findByStatusAndQueueTypeOrderByCreatedAtAsc(TicketStatus.EN_ESPERA, QueueType.PERSONAL_BANKER))
            .thenReturn(List.of());
        when(ticketRepository.findByStatusAndQueueTypeOrderByCreatedAtAsc(TicketStatus.EN_ESPERA, QueueType.CAJA))
            .thenReturn(List.of());

        // When
        queueManagementService.procesarAsignacionAutomatica();

        // Then
        ArgumentCaptor<Ticket> ticketCaptor = ArgumentCaptor.forClass(Ticket.class);
        verify(ticketRepository).save(ticketCaptor.capture());
        
        Ticket ticketAsignado = ticketCaptor.getValue();
        assertThat(ticketAsignado.getStatus()).isEqualTo(TicketStatus.ATENDIENDO);
        assertThat(ticketAsignado.getAssignedAdvisor()).isEqualTo(advisor);
        assertThat(ticketAsignado.getAssignedModuleNumber()).isEqualTo(advisor.getModuleNumber());

        verify(advisorService).incrementarTicketsAsignados(advisor.getId());
        verify(telegramService).enviarMensajeEsTuTurno(ticket);
    }

    @Test
    @DisplayName("procesarAsignacionAutomatica - sin asesor disponible - no debe asignar ticket")
    void procesarAsignacionAutomatica_sinAsesorDisponible_noDebeAsignarTicket() {
        // Given
        when(advisorService.obtenerAsesorDisponible()).thenReturn(Optional.empty());

        // When
        queueManagementService.procesarAsignacionAutomatica();

        // Then
        verify(ticketRepository, never()).save(any());
        verify(advisorService, never()).incrementarTicketsAsignados(anyLong());
        verify(telegramService, never()).enviarMensajeEsTuTurno(any());
    }

    @Test
    @DisplayName("procesarAsignacionAutomatica - sin tickets pendientes - no debe asignar")
    void procesarAsignacionAutomatica_sinTicketsPendientes_noDebeAsignar() {
        // Given
        Advisor advisor = TestDataBuilder.defaultAdvisor().build();
        when(advisorService.obtenerAsesorDisponible()).thenReturn(Optional.of(advisor));
        when(ticketRepository.findByStatusAndQueueTypeOrderByCreatedAtAsc(any(), any()))
            .thenReturn(List.of());

        // When
        queueManagementService.procesarAsignacionAutomatica();

        // Then
        verify(ticketRepository, never()).save(any());
        verify(advisorService, never()).incrementarTicketsAsignados(anyLong());
    }

    @Test
    @DisplayName("procesarAsignacionAutomatica - debe respetar prioridad de colas RN-002")
    void procesarAsignacionAutomatica_debeRespetarPrioridadDeColas() {
        // Given
        Advisor advisor = TestDataBuilder.defaultAdvisor().build();
        Ticket ticketCaja = TestDataBuilder.defaultTicket().queueType(QueueType.CAJA).build();
        Ticket ticketGerencia = TestDataBuilder.defaultTicket().queueType(QueueType.GERENCIA).build();

        when(advisorService.obtenerAsesorDisponible()).thenReturn(Optional.of(advisor));
        when(ticketRepository.findByStatusAndQueueTypeOrderByCreatedAtAsc(TicketStatus.EN_ESPERA, QueueType.GERENCIA))
            .thenReturn(List.of(ticketGerencia));
        when(ticketRepository.findByStatusAndQueueTypeOrderByCreatedAtAsc(TicketStatus.EN_ESPERA, QueueType.EMPRESAS))
            .thenReturn(List.of());
        when(ticketRepository.findByStatusAndQueueTypeOrderByCreatedAtAsc(TicketStatus.EN_ESPERA, QueueType.PERSONAL_BANKER))
            .thenReturn(List.of());
        when(ticketRepository.findByStatusAndQueueTypeOrderByCreatedAtAsc(TicketStatus.EN_ESPERA, QueueType.CAJA))
            .thenReturn(List.of(ticketCaja));

        // When
        queueManagementService.procesarAsignacionAutomatica();

        // Then
        ArgumentCaptor<Ticket> ticketCaptor = ArgumentCaptor.forClass(Ticket.class);
        verify(ticketRepository).save(ticketCaptor.capture());
        
        // Debe asignar GERENCIA antes que CAJA
        assertThat(ticketCaptor.getValue().getQueueType()).isEqualTo(QueueType.GERENCIA);
    }

    @Test
    @DisplayName("actualizarPosicionesEnCola - debe actualizar posiciones y cambiar a PROXIMO")
    void actualizarPosicionesEnCola_debeActualizarPosicionesYCambiarAProximo() {
        // Given
        Ticket ticket1 = TestDataBuilder.defaultTicket()
            .positionInQueue(5)
            .status(TicketStatus.EN_ESPERA)
            .build();
        Ticket ticket2 = TestDataBuilder.defaultTicket()
            .positionInQueue(4)
            .status(TicketStatus.EN_ESPERA)
            .build();
        Ticket ticket3 = TestDataBuilder.defaultTicket()
            .positionInQueue(3)
            .status(TicketStatus.EN_ESPERA)
            .build();

        when(ticketRepository.findByStatusAndQueueTypeOrderByCreatedAtAsc(
            TicketStatus.EN_ESPERA, QueueType.PERSONAL_BANKER))
            .thenReturn(Arrays.asList(ticket1, ticket2, ticket3));

        // When
        queueManagementService.actualizarPosicionesEnCola(QueueType.PERSONAL_BANKER);

        // Then
        ArgumentCaptor<Ticket> ticketCaptor = ArgumentCaptor.forClass(Ticket.class);
        verify(ticketRepository, times(3)).save(ticketCaptor.capture());
        
        List<Ticket> ticketsGuardados = ticketCaptor.getAllValues();
        
        // Verificar posiciones actualizadas
        assertThat(ticketsGuardados.get(0).getPositionInQueue()).isEqualTo(1);
        assertThat(ticketsGuardados.get(1).getPositionInQueue()).isEqualTo(2);
        assertThat(ticketsGuardados.get(2).getPositionInQueue()).isEqualTo(3);
        
        // Verificar que tickets con posición <= 3 cambian a PROXIMO
        assertThat(ticketsGuardados.get(0).getStatus()).isEqualTo(TicketStatus.PROXIMO);
        assertThat(ticketsGuardados.get(1).getStatus()).isEqualTo(TicketStatus.PROXIMO);
        assertThat(ticketsGuardados.get(2).getStatus()).isEqualTo(TicketStatus.PROXIMO);
    }

    @Test
    @DisplayName("procesarAsignacionAutomatica - error en telegram no debe fallar asignación")
    void procesarAsignacionAutomatica_errorEnTelegramNoDebeFallarAsignacion() {
        // Given
        Advisor advisor = TestDataBuilder.defaultAdvisor().build();
        Ticket ticket = TestDataBuilder.defaultTicket().build();

        when(advisorService.obtenerAsesorDisponible()).thenReturn(Optional.of(advisor));
        when(ticketRepository.findByStatusAndQueueTypeOrderByCreatedAtAsc(any(), any()))
            .thenReturn(List.of()).thenReturn(List.of()).thenReturn(List.of(ticket)).thenReturn(List.of());
        doThrow(new RuntimeException("Telegram error")).when(telegramService).enviarMensajeEsTuTurno(ticket);

        // When
        queueManagementService.procesarAsignacionAutomatica();

        // Then
        verify(ticketRepository).save(any(Ticket.class));
        verify(advisorService).incrementarTicketsAsignados(advisor.getId());
        // Error en telegram no debe impedir la asignación
    }
}