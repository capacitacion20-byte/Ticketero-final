package com.example.ticketero.service;

import com.example.ticketero.exception.TicketActivoExistenteException;
import com.example.ticketero.model.dto.request.TicketCreateRequest;
import com.example.ticketero.model.dto.response.TicketResponse;
import com.example.ticketero.model.entity.Ticket;
import com.example.ticketero.model.enums.QueueType;
import com.example.ticketero.model.enums.TicketStatus;
import com.example.ticketero.repository.TicketRepository;
import com.example.ticketero.testutil.TestDataBuilder;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("TicketService Tests")
class TicketServiceTest {

    @Mock
    private TicketRepository ticketRepository;

    @Mock
    private NotificationService notificationService;

    @InjectMocks
    private TicketService ticketService;

    @Test
    @DisplayName("crearTicket - con datos válidos - debe crear ticket y programar mensajes")
    void crearTicket_conDatosValidos_debeCrearTicketYProgramarMensajes() {
        // Given
        TicketCreateRequest request = TestDataBuilder.defaultTicketCreateRequest();
        Ticket ticketGuardado = TestDataBuilder.defaultTicket().build();
        
        when(ticketRepository.findByNationalIdAndStatusIn(eq("12345678-9"), anyList()))
            .thenReturn(Optional.empty());
        when(ticketRepository.countByQueueTypeAndStatus(any(), any())).thenReturn(0L);
        when(ticketRepository.countByQueueTypeAndStatusInAndCreatedAtBefore(any(), any(), any()))
            .thenReturn(0L);
        when(ticketRepository.save(any(Ticket.class))).thenReturn(ticketGuardado);

        // When
        TicketResponse response = ticketService.crearTicket(request);

        // Then
        assertThat(response).isNotNull();
        assertThat(response.numero()).isEqualTo("P01");
        assertThat(response.queueType()).isEqualTo("PERSONAL_BANKER");
        assertThat(response.status()).isEqualTo("EN_ESPERA");

        ArgumentCaptor<Ticket> ticketCaptor = ArgumentCaptor.forClass(Ticket.class);
        verify(ticketRepository).save(ticketCaptor.capture());
        
        Ticket ticketCreado = ticketCaptor.getValue();
        assertThat(ticketCreado.getNationalId()).isEqualTo("12345678-9");
        assertThat(ticketCreado.getQueueType()).isEqualTo(QueueType.PERSONAL_BANKER);
        assertThat(ticketCreado.getStatus()).isEqualTo(TicketStatus.EN_ESPERA);
        
        verify(notificationService).programarMensajes(ticketGuardado);
    }

    @Test
    @DisplayName("crearTicket - con ticket activo existente - debe lanzar excepción")
    void crearTicket_conTicketActivoExistente_debeLanzarExcepcion() {
        // Given
        TicketCreateRequest request = TestDataBuilder.defaultTicketCreateRequest();
        Ticket ticketExistente = TestDataBuilder.defaultTicket().build();
        
        when(ticketRepository.findByNationalIdAndStatusIn(eq("12345678-9"), anyList()))
            .thenReturn(Optional.of(ticketExistente));

        // When & Then
        assertThatThrownBy(() -> ticketService.crearTicket(request))
            .isInstanceOf(TicketActivoExistenteException.class)
            .hasMessageContaining("Ya tienes un ticket activo: P01");

        verify(ticketRepository, never()).save(any());
        verify(notificationService, never()).programarMensajes(any());
    }

    @Test
    @DisplayName("crearTicket - sin teléfono - debe crear ticket sin programar mensajes")
    void crearTicket_sinTelefono_debeCrearTicketSinProgramarMensajes() {
        // Given
        TicketCreateRequest request = new TicketCreateRequest(
            "12345678-9", null, "Sucursal Centro", QueueType.CAJA
        );
        Ticket ticketGuardado = TestDataBuilder.defaultTicket()
            .telefono(null)
            .queueType(QueueType.CAJA)
            .numero("C01")
            .build();
        
        when(ticketRepository.findByNationalIdAndStatusIn(anyString(), anyList()))
            .thenReturn(Optional.empty());
        when(ticketRepository.countByQueueTypeAndStatus(any(), any())).thenReturn(0L);
        when(ticketRepository.countByQueueTypeAndStatusInAndCreatedAtBefore(any(), any(), any()))
            .thenReturn(0L);
        when(ticketRepository.save(any(Ticket.class))).thenReturn(ticketGuardado);

        // When
        TicketResponse response = ticketService.crearTicket(request);

        // Then
        assertThat(response).isNotNull();
        verify(ticketRepository).save(any(Ticket.class));
        verify(notificationService, never()).programarMensajes(any());
    }

    @Test
    @DisplayName("obtenerTicketPorCodigo - con código existente - debe retornar ticket")
    void obtenerTicketPorCodigo_conCodigoExistente_debeRetornarTicket() {
        // Given
        UUID codigo = UUID.randomUUID();
        Ticket ticket = TestDataBuilder.defaultTicket().codigoReferencia(codigo).build();
        
        when(ticketRepository.findByCodigoReferencia(codigo))
            .thenReturn(Optional.of(ticket));

        // When
        Optional<TicketResponse> response = ticketService.obtenerTicketPorCodigo(codigo);

        // Then
        assertThat(response).isPresent();
        assertThat(response.get().codigoReferencia()).isEqualTo(codigo);
        assertThat(response.get().numero()).isEqualTo("P01");
    }

    @Test
    @DisplayName("obtenerTicketPorCodigo - con código inexistente - debe retornar empty")
    void obtenerTicketPorCodigo_conCodigoInexistente_debeRetornarEmpty() {
        // Given
        UUID codigo = UUID.randomUUID();
        
        when(ticketRepository.findByCodigoReferencia(codigo))
            .thenReturn(Optional.empty());

        // When
        Optional<TicketResponse> response = ticketService.obtenerTicketPorCodigo(codigo);

        // Then
        assertThat(response).isEmpty();
    }

    @Test
    @DisplayName("obtenerTicketPorNumero - con número existente - debe retornar ticket")
    void obtenerTicketPorNumero_conNumeroExistente_debeRetornarTicket() {
        // Given
        String numero = "P01";
        Ticket ticket = TestDataBuilder.defaultTicket().numero(numero).build();
        
        when(ticketRepository.findByNumero(numero))
            .thenReturn(Optional.of(ticket));

        // When
        Optional<TicketResponse> response = ticketService.obtenerTicketPorNumero(numero);

        // Then
        assertThat(response).isPresent();
        assertThat(response.get().numero()).isEqualTo(numero);
        assertThat(response.get().queueType()).isEqualTo("PERSONAL_BANKER");
    }
}