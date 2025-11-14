package proyecto2025.charruabus.Service;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import proyecto2025.charruabus.Dto.Mantenimiento.AsignarMantenimientoDto;
import proyecto2025.charruabus.Dto.Mantenimiento.MantenimientoDto;
import proyecto2025.charruabus.Exception.MovimientoInvalidDateRangeException;
import proyecto2025.charruabus.Model.MovimientoOmnibus;
import proyecto2025.charruabus.Model.Omnibus;
import proyecto2025.charruabus.Repository.MovimientoOmnibusRepository;
import proyecto2025.charruabus.Repository.OmnibusRepository;
import proyecto2025.charruabus.Type.TipoMovimientoOmnibus;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

@ExtendWith(MockitoExtension.class)
class MantenimientoServiceTest {

    @Mock
    private OmnibusRepository omnibusRepository;

    @Mock
    private MovimientoOmnibusRepository movimientoOmnibusRepository;

    @InjectMocks
    private MantenimientoService service;

    private AsignarMantenimientoDto dto;
    private Omnibus omnibus;

    @BeforeEach
    void setUp() {
        dto = new AsignarMantenimientoDto();
        dto.setIdOmnibus(1L);
        dto.setMotivo("Revisión general");
        dto.setFechaInicio(LocalDateTime.now().plusDays(1));
        dto.setFechaFin(LocalDateTime.now().plusDays(2));

        omnibus = Omnibus.builder()
                .id(1L)
                .matricula("ABC-123")
                .cantidadAsientos(50)
                .activo(true)
                .build();
    }

    @Test
    void asignarMantenimientoExito() {
        when(omnibusRepository.findByIdAndActivoTrue(1L))
                .thenReturn(Optional.of(omnibus));
        when(movimientoOmnibusRepository
                .findByOmnibusIdAndFechaFinGreaterThanEqualAndFechaInicioLessThanEqual(
                        eq(1L), any(), any()))
                .thenReturn(Collections.emptyList());

        MantenimientoDto result = service.asignarMantenimiento(dto);

        assertThat(result.getMotivo()).isEqualTo("Revisión general");
        verify(movimientoOmnibusRepository).save(any(MovimientoOmnibus.class));
    }

    @Test
    void asignarMantenimientoOmnibusNoEncontrado() {
        when(omnibusRepository.findByIdAndActivoTrue(1L))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.asignarMantenimiento(dto))
                .isInstanceOf(EntityNotFoundException.class)
                .hasMessageContaining("Ómnibus activo no encontrado");
    }

    @Test
    void asignarMantenimientoFechaFinAnteriorAInicio() {
        dto.setFechaFin(dto.getFechaInicio().minusHours(1));
        when(omnibusRepository.findByIdAndActivoTrue(1L))
                .thenReturn(Optional.of(omnibus));

        assertThatThrownBy(() -> service.asignarMantenimiento(dto))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("La fecha de fin no puede ser anterior a la fecha de inicio");
    }

    @Test
    void asignarMantenimientoSolapamientoConMovimiento() {
        when(omnibusRepository.findByIdAndActivoTrue(1L))
                .thenReturn(Optional.of(omnibus));
        when(movimientoOmnibusRepository
                .findByOmnibusIdAndFechaFinGreaterThanEqualAndFechaInicioLessThanEqual(
                        eq(1L), any(), any()))
                .thenReturn(List.of(MovimientoOmnibus.builder().id(42L).build()));

        assertThatThrownBy(() -> service.asignarMantenimiento(dto))
                .isInstanceOf(MovimientoInvalidDateRangeException.class)
                .hasMessageContaining("El ómnibus ya tiene un viaje o mantenimiento en ese rango de fechas");
    }
}
