package com.example.ticketero.service;

import com.example.ticketero.model.entity.Advisor;
import com.example.ticketero.model.enums.AdvisorStatus;
import com.example.ticketero.repository.AdvisorRepository;
import com.example.ticketero.testutil.TestDataBuilder;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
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
@DisplayName("AdvisorService Tests")
class AdvisorServiceTest {

    @Mock
    private AdvisorRepository advisorRepository;

    @InjectMocks
    private AdvisorService advisorService;

    @Test
    @DisplayName("obtenerAsesorDisponible - con asesores disponibles - debe retornar el de menor carga")
    void obtenerAsesorDisponible_conAsesoresDisponibles_debeRetornarElDeMenorCarga() {
        // Given
        Advisor advisor1 = TestDataBuilder.defaultAdvisor()
            .assignedTicketsCount(3)
            .build();
        Advisor advisor2 = TestDataBuilder.defaultAdvisor()
            .id(2L)
            .assignedTicketsCount(1)
            .build();
        
        when(advisorRepository.findAvailableAdvisorsOrderByAssignedTicketsCount())
            .thenReturn(Arrays.asList(advisor2, advisor1)); // Ya ordenado por carga

        // When
        Optional<Advisor> result = advisorService.obtenerAsesorDisponible();

        // Then
        assertThat(result).isPresent();
        assertThat(result.get().getId()).isEqualTo(2L);
        assertThat(result.get().getAssignedTicketsCount()).isEqualTo(1);
    }

    @Test
    @DisplayName("obtenerAsesorDisponible - sin asesores disponibles - debe retornar empty")
    void obtenerAsesorDisponible_sinAsesoresDisponibles_debeRetornarEmpty() {
        // Given
        when(advisorRepository.findAvailableAdvisorsOrderByAssignedTicketsCount())
            .thenReturn(List.of());

        // When
        Optional<Advisor> result = advisorService.obtenerAsesorDisponible();

        // Then
        assertThat(result).isEmpty();
    }

    @Test
    @DisplayName("cambiarEstadoAsesor - con ID válido - debe cambiar estado")
    void cambiarEstadoAsesor_conIdValido_debeCambiarEstado() {
        // Given
        Long advisorId = 1L;
        Advisor advisor = TestDataBuilder.defaultAdvisor()
            .status(AdvisorStatus.AVAILABLE)
            .build();
        
        when(advisorRepository.findById(advisorId)).thenReturn(Optional.of(advisor));

        // When
        advisorService.cambiarEstadoAsesor(advisorId, AdvisorStatus.OFFLINE);

        // Then
        ArgumentCaptor<Advisor> advisorCaptor = ArgumentCaptor.forClass(Advisor.class);
        verify(advisorRepository).save(advisorCaptor.capture());
        
        Advisor advisorGuardado = advisorCaptor.getValue();
        assertThat(advisorGuardado.getStatus()).isEqualTo(AdvisorStatus.OFFLINE);
    }

    @Test
    @DisplayName("cambiarEstadoAsesor - con ID inexistente - debe lanzar excepción")
    void cambiarEstadoAsesor_conIdInexistente_debeLanzarExcepcion() {
        // Given
        Long advisorId = 999L;
        when(advisorRepository.findById(advisorId)).thenReturn(Optional.empty());

        // When & Then
        assertThatThrownBy(() -> advisorService.cambiarEstadoAsesor(advisorId, AdvisorStatus.OFFLINE))
            .isInstanceOf(RuntimeException.class)
            .hasMessageContaining("Asesor no encontrado: 999");

        verify(advisorRepository, never()).save(any());
    }

    @Test
    @DisplayName("incrementarTicketsAsignados - debe incrementar contador y cambiar a BUSY")
    void incrementarTicketsAsignados_debeIncrementarContadorYCambiarABusy() {
        // Given
        Long advisorId = 1L;
        Advisor advisor = TestDataBuilder.defaultAdvisor()
            .assignedTicketsCount(2)
            .status(AdvisorStatus.AVAILABLE)
            .build();
        
        when(advisorRepository.findById(advisorId)).thenReturn(Optional.of(advisor));

        // When
        advisorService.incrementarTicketsAsignados(advisorId);

        // Then
        ArgumentCaptor<Advisor> advisorCaptor = ArgumentCaptor.forClass(Advisor.class);
        verify(advisorRepository).save(advisorCaptor.capture());
        
        Advisor advisorGuardado = advisorCaptor.getValue();
        assertThat(advisorGuardado.getAssignedTicketsCount()).isEqualTo(3);
        assertThat(advisorGuardado.getStatus()).isEqualTo(AdvisorStatus.BUSY);
    }

    @Test
    @DisplayName("liberarAsesor - debe cambiar estado a AVAILABLE")
    void liberarAsesor_debeCambiarEstadoAAvailable() {
        // Given
        Long advisorId = 1L;
        Advisor advisor = TestDataBuilder.defaultAdvisor()
            .status(AdvisorStatus.BUSY)
            .build();
        
        when(advisorRepository.findById(advisorId)).thenReturn(Optional.of(advisor));

        // When
        advisorService.liberarAsesor(advisorId);

        // Then
        ArgumentCaptor<Advisor> advisorCaptor = ArgumentCaptor.forClass(Advisor.class);
        verify(advisorRepository).save(advisorCaptor.capture());
        
        Advisor advisorGuardado = advisorCaptor.getValue();
        assertThat(advisorGuardado.getStatus()).isEqualTo(AdvisorStatus.AVAILABLE);
    }

    @Test
    @DisplayName("obtenerTodosLosAsesores - debe retornar lista completa")
    void obtenerTodosLosAsesores_debeRetornarListaCompleta() {
        // Given
        List<Advisor> asesores = Arrays.asList(
            TestDataBuilder.defaultAdvisor().build(),
            TestDataBuilder.defaultAdvisor().id(2L).build()
        );
        
        when(advisorRepository.findAll()).thenReturn(asesores);

        // When
        List<Advisor> result = advisorService.obtenerTodosLosAsesores();

        // Then
        assertThat(result).hasSize(2);
        assertThat(result).isEqualTo(asesores);
    }

    @Test
    @DisplayName("obtenerEstadisticas - debe calcular estadísticas correctamente")
    void obtenerEstadisticas_debeCalcularEstadisticasCorrectamente() {
        // Given
        when(advisorRepository.countByStatus(AdvisorStatus.AVAILABLE)).thenReturn(3L);
        when(advisorRepository.countByStatus(AdvisorStatus.BUSY)).thenReturn(2L);
        when(advisorRepository.countByStatus(AdvisorStatus.OFFLINE)).thenReturn(1L);

        // When
        AdvisorService.AdvisorStats stats = advisorService.obtenerEstadisticas();

        // Then
        assertThat(stats.total()).isEqualTo(6L);
        assertThat(stats.available()).isEqualTo(3L);
        assertThat(stats.busy()).isEqualTo(2L);
        assertThat(stats.offline()).isEqualTo(1L);
    }

    @Test
    @DisplayName("incrementarTicketsAsignados - con ID inexistente - debe lanzar excepción")
    void incrementarTicketsAsignados_conIdInexistente_debeLanzarExcepcion() {
        // Given
        Long advisorId = 999L;
        when(advisorRepository.findById(advisorId)).thenReturn(Optional.empty());

        // When & Then
        assertThatThrownBy(() -> advisorService.incrementarTicketsAsignados(advisorId))
            .isInstanceOf(RuntimeException.class)
            .hasMessageContaining("Asesor no encontrado: 999");
    }
}