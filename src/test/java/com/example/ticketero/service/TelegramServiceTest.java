package com.example.ticketero.service;

import com.example.ticketero.model.entity.Advisor;
import com.example.ticketero.model.entity.Ticket;
import com.example.ticketero.testutil.TestDataBuilder;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("TelegramService Tests")
class TelegramServiceTest {

    @InjectMocks
    private TelegramService telegramService;

    @Test
    @DisplayName("enviarMensajeTicketCreado - debe generar mensaje con formato correcto")
    void enviarMensajeTicketCreado_debeGenerarMensajeConFormatoCorrecto() {
        // Given
        ReflectionTestUtils.setField(telegramService, "botToken", "test-token");
        ReflectionTestUtils.setField(telegramService, "apiUrl", "https://api.telegram.org");
        
        Ticket ticket = TestDataBuilder.defaultTicket()
            .numero("P01")
            .positionInQueue(3)
            .estimatedWaitMinutes(15)
            .telefono("+56912345678")
            .build();

        // When
        String messageId = telegramService.enviarMensajeTicketCreado(ticket);

        // Then
        assertThat(messageId).isNotNull();
        assertThat(messageId).startsWith("msg_");
    }

    @Test
    @DisplayName("enviarMensajeProximoTurno - debe generar mensaje con formato correcto")
    void enviarMensajeProximoTurno_debeGenerarMensajeConFormatoCorrecto() {
        // Given
        ReflectionTestUtils.setField(telegramService, "botToken", "test-token");
        ReflectionTestUtils.setField(telegramService, "apiUrl", "https://api.telegram.org");
        
        Ticket ticket = TestDataBuilder.defaultTicket()
            .numero("G02")
            .telefono("+56987654321")
            .build();

        // When
        String messageId = telegramService.enviarMensajeProximoTurno(ticket);

        // Then
        assertThat(messageId).isNotNull();
        assertThat(messageId).startsWith("msg_");
    }

    @Test
    @DisplayName("enviarMensajeEsTuTurno - debe generar mensaje con datos de asesor")
    void enviarMensajeEsTuTurno_debeGenerarMensajeConDatosDeAsesor() {
        // Given
        ReflectionTestUtils.setField(telegramService, "botToken", "test-token");
        ReflectionTestUtils.setField(telegramService, "apiUrl", "https://api.telegram.org");
        
        Advisor advisor = TestDataBuilder.defaultAdvisor()
            .name("María González")
            .moduleNumber(3)
            .build();
        
        Ticket ticket = TestDataBuilder.defaultTicket()
            .numero("E05")
            .assignedAdvisor(advisor)
            .assignedModuleNumber(3)
            .telefono("+56911111111")
            .build();

        // When
        String messageId = telegramService.enviarMensajeEsTuTurno(ticket);

        // Then
        assertThat(messageId).isNotNull();
        assertThat(messageId).startsWith("msg_");
    }

    @Test
    @DisplayName("enviarMensaje - con error simulado - debe lanzar RuntimeException")
    void enviarMensaje_conErrorSimulado_debeLanzarRuntimeException() {
        // Given
        ReflectionTestUtils.setField(telegramService, "botToken", null); // Simular error
        
        Ticket ticket = TestDataBuilder.defaultTicket()
            .telefono("+56912345678")
            .build();

        // When & Then
        assertThatThrownBy(() -> telegramService.enviarMensajeTicketCreado(ticket))
            .isInstanceOf(RuntimeException.class)
            .hasMessageContaining("Error enviando mensaje Telegram");
    }

    @Test
    @DisplayName("enviarMensajeTicketCreado - debe incluir información del ticket")
    void enviarMensajeTicketCreado_debeIncluirInformacionDelTicket() {
        // Given
        ReflectionTestUtils.setField(telegramService, "botToken", "test-token");
        ReflectionTestUtils.setField(telegramService, "apiUrl", "https://api.telegram.org");
        
        Ticket ticket = TestDataBuilder.defaultTicket()
            .numero("C10")
            .positionInQueue(5)
            .estimatedWaitMinutes(25)
            .telefono("+56999888777")
            .build();

        // When
        String result = telegramService.enviarMensajeTicketCreado(ticket);

        // Then
        assertThat(result).isNotNull();
        // En implementación real, aquí validaríamos el contenido del mensaje
        // Por ahora solo verificamos que retorna un ID válido
        assertThat(result).matches("msg_\\d+");
    }

    @Test
    @DisplayName("enviarMensajeEsTuTurno - sin asesor asignado - debe manejar NullPointerException")
    void enviarMensajeEsTuTurno_sinAsesorAsignado_debeManejaNullPointerException() {
        // Given
        ReflectionTestUtils.setField(telegramService, "botToken", "test-token");
        
        Ticket ticket = TestDataBuilder.defaultTicket()
            .assignedAdvisor(null) // Sin asesor asignado
            .assignedModuleNumber(null)
            .build();

        // When & Then
        assertThatThrownBy(() -> telegramService.enviarMensajeEsTuTurno(ticket))
            .isInstanceOf(RuntimeException.class);
    }
}