package com.example.ticketero.service;

import com.example.ticketero.model.entity.Mensaje;
import com.example.ticketero.model.entity.Ticket;
import com.example.ticketero.repository.MensajeRepository;
import com.example.ticketero.testutil.TestDataBuilder;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("NotificationService Tests")
class NotificationServiceTest {

    @Mock
    private MensajeRepository mensajeRepository;

    @InjectMocks
    private NotificationService notificationService;

    @Test
    @DisplayName("programarMensajes - con teléfono válido - debe programar 3 mensajes")
    void programarMensajes_conTelefonoValido_debeProgramar3Mensajes() {
        // Given
        Ticket ticket = TestDataBuilder.defaultTicket()
            .telefono("+56912345678")
            .estimatedWaitMinutes(30)
            .build();

        // When
        notificationService.programarMensajes(ticket);

        // Then
        ArgumentCaptor<Mensaje> mensajeCaptor = ArgumentCaptor.forClass(Mensaje.class);
        verify(mensajeRepository, times(3)).save(mensajeCaptor.capture());
        
        List<Mensaje> mensajesProgramados = mensajeCaptor.getAllValues();
        
        // Verificar que se programaron 3 mensajes
        assertThat(mensajesProgramados).hasSize(3);
        
        // Verificar plantillas
        assertThat(mensajesProgramados.get(0).getPlantilla()).isEqualTo("TOTEM_TICKET_CREADO");
        assertThat(mensajesProgramados.get(1).getPlantilla()).isEqualTo("TOTEM_PROXIMO_TURNO");
        assertThat(mensajesProgramados.get(2).getPlantilla()).isEqualTo("TOTEM_ES_TU_TURNO");
        
        // Verificar estados iniciales
        mensajesProgramados.forEach(mensaje -> {
            assertThat(mensaje.getEstadoEnvio()).isEqualTo("PENDIENTE");
            assertThat(mensaje.getIntentos()).isEqualTo(0);
            assertThat(mensaje.getTicket()).isEqualTo(ticket);
        });
    }

    @Test
    @DisplayName("programarMensajes - sin teléfono - no debe programar mensajes")
    void programarMensajes_sinTelefono_noDebeProgramarMensajes() {
        // Given
        Ticket ticket = TestDataBuilder.defaultTicket()
            .telefono(null)
            .build();

        // When
        notificationService.programarMensajes(ticket);

        // Then
        verify(mensajeRepository, never()).save(any());
    }

    @Test
    @DisplayName("programarMensajes - con teléfono vacío - no debe programar mensajes")
    void programarMensajes_conTelefonoVacio_noDebeProgramarMensajes() {
        // Given
        Ticket ticket = TestDataBuilder.defaultTicket()
            .telefono("")
            .build();

        // When
        notificationService.programarMensajes(ticket);

        // Then
        verify(mensajeRepository, never()).save(any());
    }

    @Test
    @DisplayName("programarMensajes - con teléfono blank - no debe programar mensajes")
    void programarMensajes_conTelefonoBlank_noDebeProgramarMensajes() {
        // Given
        Ticket ticket = TestDataBuilder.defaultTicket()
            .telefono("   ")
            .build();

        // When
        notificationService.programarMensajes(ticket);

        // Then
        verify(mensajeRepository, never()).save(any());
    }

    @Test
    @DisplayName("programarMensajes - debe programar mensajes con fechas correctas")
    void programarMensajes_debeProgramarMensajesConFechasCorrectas() {
        // Given
        LocalDateTime ahora = LocalDateTime.now();
        Ticket ticket = TestDataBuilder.defaultTicket()
            .telefono("+56912345678")
            .estimatedWaitMinutes(20)
            .build();

        // When
        notificationService.programarMensajes(ticket);

        // Then
        ArgumentCaptor<Mensaje> mensajeCaptor = ArgumentCaptor.forClass(Mensaje.class);
        verify(mensajeRepository, times(3)).save(mensajeCaptor.capture());
        
        List<Mensaje> mensajes = mensajeCaptor.getAllValues();
        
        // Mensaje 1: Inmediato (confirmación)
        Mensaje mensajeCreado = mensajes.get(0);
        assertThat(mensajeCreado.getFechaProgramada()).isAfterOrEqualTo(ahora);
        assertThat(mensajeCreado.getFechaProgramada()).isBeforeOrEqualTo(ahora.plusMinutes(1));
        
        // Mensaje 2: 15 minutos antes del tiempo estimado
        Mensaje mensajeProximo = mensajes.get(1);
        LocalDateTime fechaEsperadaProximo = ahora.plusMinutes(20 - 15); // 5 minutos
        assertThat(mensajeProximo.getFechaProgramada()).isAfterOrEqualTo(fechaEsperadaProximo.minusMinutes(1));
        assertThat(mensajeProximo.getFechaProgramada()).isBeforeOrEqualTo(fechaEsperadaProximo.plusMinutes(1));
        
        // Mensaje 3: Al tiempo estimado
        Mensaje mensajeTurno = mensajes.get(2);
        LocalDateTime fechaEsperadaTurno = ahora.plusMinutes(20);
        assertThat(mensajeTurno.getFechaProgramada()).isAfterOrEqualTo(fechaEsperadaTurno.minusMinutes(1));
        assertThat(mensajeTurno.getFechaProgramada()).isBeforeOrEqualTo(fechaEsperadaTurno.plusMinutes(1));
    }

    @Test
    @DisplayName("programarMensajes - debe configurar mensajes correctamente")
    void programarMensajes_debeConfigurarMensajesCorrectamente() {
        // Given
        Ticket ticket = TestDataBuilder.defaultTicket()
            .telefono("+56912345678")
            .build();

        // When
        notificationService.programarMensajes(ticket);

        // Then
        ArgumentCaptor<Mensaje> mensajeCaptor = ArgumentCaptor.forClass(Mensaje.class);
        verify(mensajeRepository, times(3)).save(mensajeCaptor.capture());
        
        List<Mensaje> mensajes = mensajeCaptor.getAllValues();
        
        // Verificar configuración común
        mensajes.forEach(mensaje -> {
            assertThat(mensaje.getTicket()).isEqualTo(ticket);
            assertThat(mensaje.getEstadoEnvio()).isEqualTo("PENDIENTE");
            assertThat(mensaje.getIntentos()).isEqualTo(0);
            assertThat(mensaje.getFechaProgramada()).isNotNull();
            assertThat(mensaje.getFechaEnvio()).isNull();
            assertThat(mensaje.getTelegramMessageId()).isNull();
        });
    }
}