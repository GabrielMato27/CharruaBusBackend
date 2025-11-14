package proyecto2025.charruabus.Service;

import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import proyecto2025.charruabus.Dto.Estadisticas.EstadisticaOmnibusDto;
import proyecto2025.charruabus.Dto.Estadisticas.EstadisticaViajePorDepartamentoDto;
import proyecto2025.charruabus.Dto.MovimientoOmnibus.AltaViajeExpresoDto;
import proyecto2025.charruabus.Dto.MovimientoOmnibus.MovimientoOmnibusDto;
import proyecto2025.charruabus.Dto.Viaje.FiltroViajeOmnibusDto;
import proyecto2025.charruabus.Exception.BusinessException;
import proyecto2025.charruabus.Exception.WarningException;
import proyecto2025.charruabus.Model.Localidad;
import proyecto2025.charruabus.Model.MovimientoOmnibus;
import proyecto2025.charruabus.Model.Omnibus;
import proyecto2025.charruabus.Repository.LocalidadRepository;
import proyecto2025.charruabus.Repository.MovimientoOmnibusRepository;
import proyecto2025.charruabus.Repository.OmnibusRepository;
import proyecto2025.charruabus.Type.TipoDepartamento;
import proyecto2025.charruabus.Type.TipoMovimientoOmnibus;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MovimientoOmnibusServiceTest {

    @Mock
    private OmnibusRepository omnibusRepository;
    @Mock
    private MovimientoOmnibusRepository movimientoOmnibusRepository;
    @Mock
    private LocalidadRepository localidadRepository;
    @InjectMocks
    private MovimientoOmnibusService service;

    private AltaViajeExpresoDto dto;
    private Omnibus omnibus;
    private Localidad origen, destino;
    private MovimientoOmnibus ultimo, siguiente;

    @BeforeEach
    void setUp() {
        dto = new AltaViajeExpresoDto();
        dto.setOmnibusId(1L);
        dto.setFechaHoraSalida(LocalDateTime.of(2025,1,1,10,0));
        dto.setFechaHoraLlegada(LocalDateTime.of(2025,1,1,12,0));
        dto.setDestinoId(2L);

        omnibus = Omnibus.builder().id(1L).build();

        origen = new Localidad();
        origen.setId(3L);
        origen.setDepartamento(TipoDepartamento.CANELONES);
        origen.setNombre("A");
        destino = new Localidad();
        destino.setId(2L);
        destino.setDepartamento(TipoDepartamento.MONTEVIDEO);
        destino.setNombre("B");

        ultimo = MovimientoOmnibus.builder()
                .id(5L)
                .tipo(TipoMovimientoOmnibus.VIAJE)
                .fechaFin(LocalDateTime.of(2024,12,31,9,0))
                .destino(origen)
                .origen(new Localidad())
                .build();

        siguiente = MovimientoOmnibus.builder()
                .id(6L)
                .tipo(TipoMovimientoOmnibus.VIAJE)
                .fechaInicio(LocalDateTime.of(2025,1,1,13,0))
                .origen(new Localidad())
                .build();
    }

    @Test
    void registrarViajeExpresoExito() {
        when(omnibusRepository.findByIdAndActivoTrue(eq(1L))).thenReturn(Optional.of(omnibus));
        when(movimientoOmnibusRepository
                .findByOmnibusIdAndFechaFinGreaterThanEqualAndFechaInicioLessThanEqual(
                        eq(1L), eq(dto.getFechaHoraSalida()), eq(dto.getFechaHoraLlegada())))
                .thenReturn(List.of());
        when(movimientoOmnibusRepository
                .findFirstByOmnibusIdAndTipoInAndFechaFinBeforeOrderByFechaFinDesc(
                        eq(1L), anyList(), eq(dto.getFechaHoraSalida())))
                .thenReturn(Optional.of(ultimo));
        when(localidadRepository.findById(eq(2L))).thenReturn(Optional.of(destino));

        MovimientoOmnibusDto result = service.registrarViajeExpreso(dto);

        assertThat(result.getTipoMovimientoOmnibus().name()).isEqualTo(TipoMovimientoOmnibus.EXPRESO.name());
        verify(movimientoOmnibusRepository).save(any(MovimientoOmnibus.class));
    }

    @Test
    void registrarViajeExpresoOmnibusNoEncontrado() {
        when(omnibusRepository.findByIdAndActivoTrue(eq(1L))).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.registrarViajeExpreso(dto))
                .isInstanceOf(EntityNotFoundException.class)
                .hasMessageContaining("Ómnibus no encontrado");
    }

    @Test
    void registrarViajeExpresoSolapamiento() {
        when(omnibusRepository.findByIdAndActivoTrue(eq(1L))).thenReturn(Optional.of(omnibus));
        when(movimientoOmnibusRepository
                .findByOmnibusIdAndFechaFinGreaterThanEqualAndFechaInicioLessThanEqual(
                        eq(1L), eq(dto.getFechaHoraSalida()), eq(dto.getFechaHoraLlegada())))
                .thenReturn(List.of(new MovimientoOmnibus()));

        assertThatThrownBy(() -> service.registrarViajeExpreso(dto))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Ya hay un viaje o mantenimiento en ese rango");
    }

    @Test
    void registrarViajeExpresoSinRegistroPrevio() {
        when(omnibusRepository.findByIdAndActivoTrue(eq(1L))).thenReturn(Optional.of(omnibus));
        when(movimientoOmnibusRepository
                .findByOmnibusIdAndFechaFinGreaterThanEqualAndFechaInicioLessThanEqual(
                        eq(1L), eq(dto.getFechaHoraSalida()), eq(dto.getFechaHoraLlegada())))
                .thenReturn(List.of());
        when(movimientoOmnibusRepository
                .findFirstByOmnibusIdAndTipoInAndFechaFinBeforeOrderByFechaFinDesc(
                        eq(1L), anyList(), eq(dto.getFechaHoraSalida())))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.registrarViajeExpreso(dto))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("No hay un registro previo");
    }

    @Test
    void registrarViajeExpresoWarningInconsistencia() {
        dto.setConfirm(false);
        when(omnibusRepository.findByIdAndActivoTrue(eq(1L))).thenReturn(Optional.of(omnibus));
        when(movimientoOmnibusRepository
                .findByOmnibusIdAndFechaFinGreaterThanEqualAndFechaInicioLessThanEqual(
                        eq(1L), eq(dto.getFechaHoraSalida()), eq(dto.getFechaHoraLlegada())))
                .thenReturn(List.of());
        when(movimientoOmnibusRepository
                .findFirstByOmnibusIdAndTipoInAndFechaFinBeforeOrderByFechaFinDesc(
                        eq(1L), anyList(), eq(dto.getFechaHoraSalida())))
                .thenReturn(Optional.of(ultimo));
        when(localidadRepository.findById(eq(2L))).thenReturn(Optional.of(destino));
        when(movimientoOmnibusRepository
                .findByOmnibusIdAndTipoInAndFechaInicioAfterAndOrigenIdNotOrderByFechaInicioAsc(
                        eq(1L), anyList(), eq(dto.getFechaHoraLlegada()), eq(2L)))
                .thenReturn(List.of(siguiente));

        assertThatThrownBy(() -> service.registrarViajeExpreso(dto))
                .isInstanceOf(WarningException.class)
                .hasMessageContaining("Atención: el siguiente viaje (ID 6)");
    }

    @Test
    void registrarViajeExpresoConfirmarInconsistencia() {
        dto.setConfirm(true);
        when(omnibusRepository.findByIdAndActivoTrue(eq(1L))).thenReturn(Optional.of(omnibus));
        when(movimientoOmnibusRepository
                .findByOmnibusIdAndFechaFinGreaterThanEqualAndFechaInicioLessThanEqual(
                        eq(1L), eq(dto.getFechaHoraSalida()), eq(dto.getFechaHoraLlegada())))
                .thenReturn(List.of());
        when(movimientoOmnibusRepository
                .findFirstByOmnibusIdAndTipoInAndFechaFinBeforeOrderByFechaFinDesc(
                        eq(1L), anyList(), eq(dto.getFechaHoraSalida())))
                .thenReturn(Optional.of(ultimo));
        when(localidadRepository.findById(eq(2L))).thenReturn(Optional.of(destino));
        when(movimientoOmnibusRepository
                .findByOmnibusIdAndTipoInAndFechaInicioAfterAndOrigenIdNotOrderByFechaInicioAsc(
                        eq(1L), anyList(), eq(dto.getFechaHoraLlegada()), eq(2L)))
                .thenReturn(List.of(siguiente));

        MovimientoOmnibusDto result = service.registrarViajeExpreso(dto);

        assertThat(result.getTipoMovimientoOmnibus().name()).isEqualTo(TipoMovimientoOmnibus.EXPRESO.name());
    }

    @Test
    void testFindViajesPorFiltro() {
        Pageable pageable = PageRequest.of(0, 10);

        Long omnibusId = 7L;
        FiltroViajeOmnibusDto filtro = new FiltroViajeOmnibusDto();
        filtro.setFechaHoraSalida(LocalDateTime.now());
        filtro.setFechaHoraLlegada(LocalDateTime.now().plusHours(1));
        filtro.setTipos(List.of());
        filtro.setOrigenId(1L);
        filtro.setDestinoId(2L);

        Omnibus omnibus = Omnibus.builder()
                .id(omnibusId)
                .matricula("XYZ-123")
                .cantidadAsientos(50)
                .activo(true)
                .build();
        MovimientoOmnibus mov = MovimientoOmnibus.builder()
                .id(7L)
                .omnibus(omnibus)
                .tipo(TipoMovimientoOmnibus.EXPRESO)
                .fechaInicio(LocalDateTime.now())
                .fechaFin(LocalDateTime.now().plusHours(2))
                .origen(null)
                .destino(null)
                .build();

        Page<MovimientoOmnibus> mockPage = new PageImpl<>(List.of(mov), pageable, 1);

        when(movimientoOmnibusRepository.findViajesPorOmnibusConFiltros(
                eq(omnibusId),
                eq(filtro.getFechaHoraSalida()),
                eq(filtro.getFechaHoraLlegada()),
                eq(filtro.getTipos()),
                eq(filtro.getOrigenId()),
                eq(filtro.getDestinoId()),
                eq(pageable)
        )).thenReturn(mockPage);

        Page<MovimientoOmnibusDto> result = service.findViajesPorFiltro(omnibusId, filtro, pageable);

        assertThat(result).hasSize(1);
        verify(movimientoOmnibusRepository).findViajesPorOmnibusConFiltros(
                eq(omnibusId),
                eq(filtro.getFechaHoraSalida()),
                eq(filtro.getFechaHoraLlegada()),
                eq(filtro.getTipos()),
                eq(filtro.getOrigenId()),
                eq(filtro.getDestinoId()),
                eq(pageable)
        );
    }

    @Test
    void testObtenerViajesPorDepartamentoPageableOrigenYDestinoNulos() {
        Pageable pageable = PageRequest.of(0, 5);
        LocalDate fecha = LocalDate.of(2025,1,1);

        when(movimientoOmnibusRepository.contarViajesTotalesPageable(any(), any(), eq("campo"), eq(false), eq(pageable)))
                .thenReturn(new PageImpl<>(List.of(new EstadisticaViajePorDepartamentoDto("X", 42L)), pageable, 1));

        Page<EstadisticaViajePorDepartamentoDto> page =
                service.obtenerViajesPorDepartamentoPageable(fecha, fecha, null, null, "campo", false, pageable);

        assertThat(page.getContent()).extracting("cantidadViajes").containsExactly(42L);
    }

    @Test
    void testObtenerViajesPorDepartamentoOrdenadoOrigenYDestinoNoNulos() {
        LocalDate fecha = LocalDate.of(2025,1,1);

        when(movimientoOmnibusRepository.contarViajesEntreDepartamentos(any(), any(), eq(TipoDepartamento.ROCHA), eq(TipoDepartamento.MONTEVIDEO)))
                .thenReturn(7L);

        List<EstadisticaViajePorDepartamentoDto> list =
                service.obtenerViajesPorDepartamentoOrdenado(fecha, fecha, TipoDepartamento.ROCHA, TipoDepartamento.MONTEVIDEO, "c", true);

        assertThat(list).hasSize(1)
                .first().extracting("cantidadViajes").isEqualTo(7L);
    }

    @Test
    void testObtenerCantidadViajesPorOmnibusPageable() {
        Pageable pageable = PageRequest.of(0, 3);
        LocalDate fecha = LocalDate.of(2025,1,1);

        Page<EstadisticaOmnibusDto> mock = new PageImpl<>(List.of(new EstadisticaOmnibusDto("B",5)));
        when(movimientoOmnibusRepository.contarViajesPorOmnibusPageable(any(), any(), eq("o"), eq(true), eq(pageable)))
                .thenReturn(mock);

        Page<EstadisticaOmnibusDto> page =
                service.obtenerCantidadViajesPorOmnibusPageable(fecha, fecha, "o", true, pageable);

        assertThat(page.getContent()).first().extracting("cantidad").isEqualTo(5L);
    }

    @Test
    void testObtenerCantidadMantenimientosPorOmnibusOrdenado() {
        LocalDate fecha = LocalDate.of(2025,1,1);

        when(movimientoOmnibusRepository.contarMantenimientosPorOmnibusOrdenado(any(), any(), eq("m"), eq(false)))
                .thenReturn(List.of(new EstadisticaOmnibusDto("C",9)));

        List<EstadisticaOmnibusDto> list =
                service.obtenerCantidadMantenimientosPorOmnibusOrdenado(fecha, fecha, "m", false);

        assertThat(list).first().extracting("cantidad").isEqualTo(9L);
    }

    @Test
    void testObtenerCantidadMantenimientosPorOmnibusPageable() {
        Pageable pageable = PageRequest.of(0, 5);

        EstadisticaOmnibusDto dto = new EstadisticaOmnibusDto("ABC-123", 3L);
        Page<EstadisticaOmnibusDto> pageMock = new PageImpl<>(List.of(dto), pageable, 1);
        when(movimientoOmnibusRepository.contarMantenimientosPorOmnibusPageable(
                any(LocalDateTime.class),
                any(LocalDateTime.class),
                eq("campo"),
                eq(true),
                eq(pageable)
        )).thenReturn(pageMock);

        Page<EstadisticaOmnibusDto> result = service.obtenerCantidadMantenimientosPorOmnibusPageable(
                LocalDate.of(2025,1,1),
                LocalDate.of(2025,1,31),
                "campo",
                true,
                pageable
        );

        assertThat(result).isSameAs(pageMock);
        verify(movimientoOmnibusRepository).contarMantenimientosPorOmnibusPageable(
                any(LocalDateTime.class),
                any(LocalDateTime.class),
                eq("campo"),
                eq(true),
                eq(pageable)
        );
    }

    @Test
    void testObtenerCantidadViajesPorOmnibusOrdenado() {
        List<EstadisticaOmnibusDto> listaMock = List.of(
                new EstadisticaOmnibusDto("BUS-1", 5L),
                new EstadisticaOmnibusDto("BUS-2", 2L)
        );
        when(movimientoOmnibusRepository.contarViajesPorOmnibusOrdenado(
                any(LocalDateTime.class),
                any(LocalDateTime.class),
                eq("matricula"),
                eq(false)
        )).thenReturn(listaMock);

        List<EstadisticaOmnibusDto> result = service.obtenerCantidadViajesPorOmnibusOrdenado(
                LocalDate.of(2025,2,1),
                LocalDate.of(2025,2,28),
                "matricula",
                false
        );

        assertThat(result).isSameAs(listaMock);
        verify(movimientoOmnibusRepository).contarViajesPorOmnibusOrdenado(
                any(LocalDateTime.class),
                any(LocalDateTime.class),
                eq("matricula"),
                eq(false)
        );
    }

    @Test
    void testObtenerViajesPorDepartamentoPageableAmbosOrigenDestino() {
        Pageable pageable = PageRequest.of(0, 3);

        EstadisticaViajePorDepartamentoDto dto = new EstadisticaViajePorDepartamentoDto("DURAZNO", 7L);
        Page<EstadisticaViajePorDepartamentoDto> pageMock = new PageImpl<>(List.of(dto), pageable, 1);
        when(movimientoOmnibusRepository.contarViajesEntreDepartamentos(
                any(LocalDateTime.class),
                any(LocalDateTime.class),
                eq(TipoDepartamento.MONTEVIDEO),
                eq(TipoDepartamento.DURAZNO)
        )).thenReturn(7L);

        Page<EstadisticaViajePorDepartamentoDto> result = service.obtenerViajesPorDepartamentoPageable(
                LocalDate.of(2025, 3, 1),
                LocalDate.of(2025, 3, 31),
                TipoDepartamento.MONTEVIDEO,
                TipoDepartamento.DURAZNO,
                "campo",
                true,
                pageable
        );

        assertThat(result.getContent()).containsExactly(dto);
        verify(movimientoOmnibusRepository).contarViajesEntreDepartamentos(
                any(LocalDateTime.class),
                any(LocalDateTime.class),
                eq(TipoDepartamento.MONTEVIDEO),
                eq(TipoDepartamento.DURAZNO)
        );
    }

    @Test
    void testObtenerViajesPorDepartamentoPageableSoloOrigen() {
        Pageable pageable = PageRequest.of(1, 2);

        Page<EstadisticaViajePorDepartamentoDto> pageMock = new PageImpl<>(List.of(), pageable, 0);
        when(movimientoOmnibusRepository.contarViajesAgrupadoPorDestinoPageable(
                any(LocalDateTime.class),
                any(LocalDateTime.class),
                eq(TipoDepartamento.MALDONADO),
                eq("orden"),
                eq(false),
                eq(pageable)
        )).thenReturn(pageMock);

        Page<EstadisticaViajePorDepartamentoDto> result = service.obtenerViajesPorDepartamentoPageable(
                LocalDate.of(2025, 4, 1),
                LocalDate.of(2025, 4, 30),
                TipoDepartamento.MALDONADO,
                null,
                "orden",
                false,
                pageable
        );

        assertThat(result).isSameAs(pageMock);
        verify(movimientoOmnibusRepository).contarViajesAgrupadoPorDestinoPageable(
                any(LocalDateTime.class),
                any(LocalDateTime.class),
                eq(TipoDepartamento.MALDONADO),
                eq("orden"),
                eq(false),
                eq(pageable)
        );
    }

    @Test
    void testObtenerViajesPorDepartamentoPageableSoloDestino() {
        Pageable pageable = PageRequest.of(2, 4);

        Page<EstadisticaViajePorDepartamentoDto> pageMock = new PageImpl<>(List.of(), pageable, 0);
        when(movimientoOmnibusRepository.contarViajesAgrupadoPorOrigenPageable(
                any(LocalDateTime.class),
                any(LocalDateTime.class),
                eq(TipoDepartamento.ROCHA),
                eq("campo"),
                eq(true),
                eq(pageable)
        )).thenReturn(pageMock);

        Page<EstadisticaViajePorDepartamentoDto> result = service.obtenerViajesPorDepartamentoPageable(
                LocalDate.of(2025, 5, 1),
                LocalDate.of(2025, 5, 31),
                null,
                TipoDepartamento.ROCHA,
                "campo",
                true,
                pageable
        );

        assertThat(result).isSameAs(pageMock);
        verify(movimientoOmnibusRepository).contarViajesAgrupadoPorOrigenPageable(
                any(LocalDateTime.class),
                any(LocalDateTime.class),
                eq(TipoDepartamento.ROCHA),
                eq("campo"),
                eq(true),
                eq(pageable)
        );
    }

    @Test
    void testObtenerViajesPorDepartamentoOrdenadoSoloOrigen() {
        List<EstadisticaViajePorDepartamentoDto> expected = List.of(
                new EstadisticaViajePorDepartamentoDto("A", 5L),
                new EstadisticaViajePorDepartamentoDto("B", 3L)
        );
        when(movimientoOmnibusRepository.contarViajesAgrupadoPorDestinoOrdenado(
                any(LocalDateTime.class),
                any(LocalDateTime.class),
                eq(TipoDepartamento.CANELONES),
                eq("campo"),
                eq(true)
        )).thenReturn(expected);

        List<EstadisticaViajePorDepartamentoDto> result = service.obtenerViajesPorDepartamentoOrdenado(
                LocalDate.of(2025, 7, 1),
                LocalDate.of(2025, 7, 31),
                TipoDepartamento.CANELONES,
                null,
                "campo",
                true
        );

        assertThat(result).isSameAs(expected);
        verify(movimientoOmnibusRepository).contarViajesAgrupadoPorDestinoOrdenado(
                any(LocalDateTime.class),
                any(LocalDateTime.class),
                eq(TipoDepartamento.CANELONES),
                eq("campo"),
                eq(true)
        );
    }

    @Test
    void testObtenerViajesPorDepartamentoOrdenadoSoloDestino() {
        List<EstadisticaViajePorDepartamentoDto> expected = List.of(
                new EstadisticaViajePorDepartamentoDto("X", 10L)
        );
        when(movimientoOmnibusRepository.contarViajesAgrupadoPorOrigenOrdenado(
                any(LocalDateTime.class),
                any(LocalDateTime.class),
                eq(TipoDepartamento.ROCHA),
                eq("orden"),
                eq(false)
        )).thenReturn(expected);

        List<EstadisticaViajePorDepartamentoDto> result = service.obtenerViajesPorDepartamentoOrdenado(
                LocalDate.of(2025, 8, 1),
                LocalDate.of(2025, 8, 31),
                null,
                TipoDepartamento.ROCHA,
                "orden",
                false
        );

        assertThat(result).isSameAs(expected);
        verify(movimientoOmnibusRepository).contarViajesAgrupadoPorOrigenOrdenado(
                any(LocalDateTime.class),
                any(LocalDateTime.class),
                eq(TipoDepartamento.ROCHA),
                eq("orden"),
                eq(false)
        );
    }

    @Test
    void testObtenerViajesPorDepartamentoOrdenadoSinOrigenNiDestino() {
        List<EstadisticaViajePorDepartamentoDto> expected = List.of(
                new EstadisticaViajePorDepartamentoDto("ALL", 20L)
        );
        when(movimientoOmnibusRepository.contarViajesTotalesOrdenado(
                any(LocalDateTime.class),
                any(LocalDateTime.class)
        )).thenReturn(expected);

        List<EstadisticaViajePorDepartamentoDto> result = service.obtenerViajesPorDepartamentoOrdenado(
                LocalDate.of(2025, 9, 1),
                LocalDate.of(2025, 9, 30),
                null,
                null,
                "ignored",
                true
        );

        assertThat(result).isSameAs(expected);
        verify(movimientoOmnibusRepository).contarViajesTotalesOrdenado(
                any(LocalDateTime.class),
                any(LocalDateTime.class)
        );
    }

}
