package proyecto2025.charruabus.Service;

import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import proyecto2025.charruabus.Dto.Viaje.*;
import proyecto2025.charruabus.Exception.BusinessException;
import proyecto2025.charruabus.Exception.WarningException;
import proyecto2025.charruabus.Model.*;
import proyecto2025.charruabus.Repository.*;
import proyecto2025.charruabus.Type.TipoDepartamento;
import proyecto2025.charruabus.Type.TipoEstadoAsiento;
import proyecto2025.charruabus.Type.TipoEstadoPasaje;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ViajeServiceTest {

    @Mock
    OmnibusRepository omnibusRepository;

    @Mock
    MovimientoOmnibusRepository movimientoOmnibusRepository;

    @Mock
    ViajeRepository viajeRepository;

    @Mock
    ViajeAsientoRepository viajeAsientoRepository;

    @Mock
    AsientoRepository asientoRepository;

    @Mock
    LocalidadRepository localidadRepository;

    @Mock
    PasajeRepository pasajeRepository;

    @Mock
    CompraService compraService;

    @InjectMocks
    ViajeService service;

    @Test
    void testAltaViajeOmnibusNoExiste() {
        AltaViajeDto dto = AltaViajeDto.builder()
                .omnibusId(99L)
                .origenId(1L)
                .destinoId(2L)
                .fechaHoraSalida(LocalDateTime.now().plusHours(1))
                .fechaHoraLlegada(LocalDateTime.now().plusHours(2))
                .paradas(List.of(
                        new AltaParadaDto(1L, 1),
                        new AltaParadaDto(2L, 2)
                ))
                .precio(BigDecimal.TEN)
                .confirm(true)
                .build();
        when(omnibusRepository.findByIdAndActivoTrue(99L))
                .thenReturn(Optional.empty());

        assertThrows(EntityNotFoundException.class, () ->
                service.altaViaje(dto),
                "Ómnibus no encontrado"
        );
        verify(omnibusRepository).findByIdAndActivoTrue(99L);
    }

    @Test
    void testAltaViajeHaySolapamiento() {
        Long busId = 1L;
        LocalDateTime salida = LocalDateTime.now().plusDays(1);
        LocalDateTime llegada = salida.plusHours(2);
        AltaViajeDto dto = AltaViajeDto.builder()
                .omnibusId(busId).origenId(1L).destinoId(2L)
                .fechaHoraSalida(salida).fechaHoraLlegada(llegada)
                .paradas(List.of(
                        new AltaParadaDto(1L, 1),
                        new AltaParadaDto(2L, 2)
                ))
                .precio(BigDecimal.ONE).confirm(true).build();

        Omnibus bus = new Omnibus(); bus.setId(busId);
        when(omnibusRepository.findByIdAndActivoTrue(busId))
                .thenReturn(Optional.of(bus));
        when(localidadRepository.findById(1L))
                .thenReturn(Optional.of(new Localidad()));
        when(localidadRepository.findById(2L))
                .thenReturn(Optional.of(new Localidad()));
        when(movimientoOmnibusRepository
                .findByOmnibusIdAndFechaFinGreaterThanEqualAndFechaInicioLessThanEqual(
                        eq(busId), eq(salida), eq(llegada)))
                .thenReturn(List.of(new MovimientoOmnibus()));

        assertThrows(BusinessException.class, () ->
                service.altaViaje(dto),
                "El ómnibus tiene otro viaje o mantenimiento en ese rango de fechas."
        );
        verify(movimientoOmnibusRepository).findByOmnibusIdAndFechaFinGreaterThanEqualAndFechaInicioLessThanEqual(busId, salida, llegada);
    }

    @Test
    void testAltaViajeExito() {
        Long busId = 1L;
        LocalDateTime salida = LocalDateTime.now().plusDays(1);
        LocalDateTime llegada = salida.plusHours(2);
        AltaViajeDto dto = AltaViajeDto.builder()
                .omnibusId(busId)
                .origenId(10L)
                .destinoId(20L)
                .fechaHoraSalida(salida).fechaHoraLlegada(llegada)
                .precio(BigDecimal.valueOf(400))
                .paradas(List.of(
                        new AltaParadaDto(10L, 1),
                        new AltaParadaDto(30L, 2),
                        new AltaParadaDto(20L, 3)
                ))
                .confirm(true).build();

        Omnibus bus = new Omnibus(); bus.setId(busId); bus.setCantidadAsientos(5);
        when(omnibusRepository.findByIdAndActivoTrue(busId))
                .thenReturn(Optional.of(bus));

        Localidad locOri = new Localidad();
        locOri.setId(10L);
        locOri.setDepartamento(TipoDepartamento.MONTEVIDEO);
        locOri.setNombre("Montevideo");

        Localidad locDest = new Localidad();
        locDest.setId(20L);
        locDest.setDepartamento(TipoDepartamento.DURAZNO);
        locDest.setNombre("Durazno");

        Localidad locInter = new Localidad();
        locInter.setId(30L);
        locInter.setDepartamento(TipoDepartamento.FLORES);
        locInter.setNombre("Flores");

        when(localidadRepository.findById(10L)).thenReturn(Optional.of(locOri));
        when(localidadRepository.findById(30L)).thenReturn(Optional.of(locInter));
        when(localidadRepository.findById(20L)).thenReturn(Optional.of(locDest));

        MovimientoOmnibus ultimo = new MovimientoOmnibus();
        ultimo.setDestino(locOri);

        when(movimientoOmnibusRepository
                .findByOmnibusIdAndFechaFinGreaterThanEqualAndFechaInicioLessThanEqual(
                        anyLong(), any(), any()))
                .thenReturn(Collections.emptyList());
        when(movimientoOmnibusRepository
                .findFirstByOmnibusIdAndTipoInAndFechaFinBeforeOrderByFechaFinDesc(
                        anyLong(), anyList(), any()))
                .thenReturn(Optional.of(ultimo));

        Asiento a1 = Asiento.builder().numero(1).omnibus(bus).build();
        Asiento a2 = Asiento.builder().numero(2).omnibus(bus).build();
        Asiento b1 = Asiento.builder().numero(1).omnibus(bus).build();

        when(asientoRepository.findByOmnibusId(busId))
                .thenReturn(List.of(a1,a2,b1));

        when(movimientoOmnibusRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(viajeRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        AltaViajeReponseDto resp = service.altaViaje(dto);

        assertNotNull(resp);
        assertEquals(salida, resp.getFechaHoraSalida());
        assertEquals(llegada, resp.getFechaHoraLlegada());
        assertEquals(3, resp.getParadas().size());
        verify(viajeRepository).save(any(Viaje.class));
    }

    @Test
    void testAltaViajePrecioPorTramoInvalido() {
        Long busId = 1L;
        LocalDateTime salida = LocalDateTime.now().plusDays(1);
        LocalDateTime llegada = salida.plusHours(2);
        AltaViajeDto dto = AltaViajeDto.builder()
                .omnibusId(busId)
                .origenId(10L)
                .destinoId(20L)
                .fechaHoraSalida(salida).fechaHoraLlegada(llegada)
                .precio(BigDecimal.valueOf(100))
                .paradas(List.of(
                        new AltaParadaDto(10L, 1),
                        new AltaParadaDto(20L, 2)
                ))
                .confirm(true).build();

        Omnibus bus = new Omnibus(); bus.setId(busId); bus.setCantidadAsientos(5);
        when(omnibusRepository.findByIdAndActivoTrue(busId))
                .thenReturn(Optional.of(bus));

        Localidad locOri = new Localidad();
        locOri.setId(10L);
        locOri.setDepartamento(TipoDepartamento.MONTEVIDEO);
        locOri.setNombre("Montevideo");

        Localidad locDest= new Localidad();
        locDest.setId(20L);
        locDest.setDepartamento(TipoDepartamento.DURAZNO);
        locDest.setNombre("Durazno");

        when(localidadRepository.findById(10L)).thenReturn(Optional.of(locOri));
        when(localidadRepository.findById(20L)).thenReturn(Optional.of(locDest));

        MovimientoOmnibus ultimo = new MovimientoOmnibus();
        ultimo.setDestino(locOri);

        when(movimientoOmnibusRepository
                .findByOmnibusIdAndFechaFinGreaterThanEqualAndFechaInicioLessThanEqual(
                        anyLong(), any(), any()))
                .thenReturn(Collections.emptyList());
        when(movimientoOmnibusRepository
                .findFirstByOmnibusIdAndTipoInAndFechaFinBeforeOrderByFechaFinDesc(
                        anyLong(), anyList(), any()))
                .thenReturn(Optional.of(ultimo));

        BusinessException ex = assertThrows(
                BusinessException.class,
                () -> service.altaViaje(dto),
                "El precio por tramo es inferior al mínimo permitido. Aumenta el precio total del viaje y prueba otra vez."
        );

        assertTrue(ex.getMessage().contains("El precio por tramo es inferior al mínimo permitido. Aumenta el precio total del viaje y prueba otra vez."));
    }

    @Test
    void testAltaViajeOrigenInvalido() {
        Long busId = 1L;
        LocalDateTime salida = LocalDateTime.now().plusDays(1);
        LocalDateTime llegada = salida.plusHours(2);

        AltaViajeDto dto = AltaViajeDto.builder()
                .omnibusId(busId)
                .origenId(999L)
                .destinoId(20L)
                .fechaHoraSalida(salida)
                .fechaHoraLlegada(llegada)
                .precio(BigDecimal.valueOf(100))
                .paradas(List.of(
                        new AltaParadaDto(999L, 1),
                        new AltaParadaDto(20L, 2)
                ))
                .confirm(true)
                .build();

        Omnibus bus = new Omnibus(); bus.setId(busId); bus.setCantidadAsientos(5);
        when(omnibusRepository.findByIdAndActivoTrue(busId)).thenReturn(Optional.of(bus));

        Localidad locOrigenDto = new Localidad();
        locOrigenDto.setId(999L);
        locOrigenDto.setNombre("Montevideo");
        locOrigenDto.setDepartamento(TipoDepartamento.MONTEVIDEO);

        Localidad locDestinoDto = new Localidad();
        locDestinoDto.setId(20L);
        locDestinoDto.setNombre("Maldonado");
        locOrigenDto.setDepartamento(TipoDepartamento.MALDONADO);

        when(localidadRepository.findById(999L)).thenReturn(Optional.of(locOrigenDto));
        when(localidadRepository.findById(20L)).thenReturn(Optional.of(locDestinoDto));

        when(movimientoOmnibusRepository
                .findByOmnibusIdAndFechaFinGreaterThanEqualAndFechaInicioLessThanEqual(
                        anyLong(), any(), any()))
                .thenReturn(Collections.emptyList());

        Localidad locUltimoDestino = new Localidad();
        locUltimoDestino.setId(123L);
        locUltimoDestino.setNombre("Mercedes");
        locUltimoDestino.setDepartamento(TipoDepartamento.SORIANO);

        MovimientoOmnibus ultimo = new MovimientoOmnibus();
        ultimo.setDestino(locUltimoDestino);

        when(movimientoOmnibusRepository
                .findFirstByOmnibusIdAndTipoInAndFechaFinBeforeOrderByFechaFinDesc(
                        anyLong(), anyList(), any()))
                .thenReturn(Optional.of(ultimo));

        BusinessException ex = assertThrows(
                BusinessException.class,
                () -> service.altaViaje(dto)
        );

        assertTrue(ex.getMessage().contains("Origen inválido: el ómnibus viene de 'Mercedes' (ID 123), por lo que el origen del nuevo viaje debe ser esa misma localidad."));
    }

    @Test
    void testAltaViajeWarningExceptionSinConfirm() {
        Long busId = 1L;
        LocalDateTime salida = LocalDateTime.of(2025, 7, 20, 10, 0);
        LocalDateTime llegada = salida.plusHours(2);

        AltaViajeDto dto = AltaViajeDto.builder()
                .omnibusId(busId)
                .origenId(10L)
                .destinoId(20L)
                .fechaHoraSalida(salida)
                .fechaHoraLlegada(llegada)
                .precio(BigDecimal.valueOf(200))
                .paradas(List.of(
                        new AltaParadaDto(10L, 1),
                        new AltaParadaDto(20L, 2)
                ))
                .confirm(false)
                .build();

        Omnibus bus = new Omnibus(); bus.setId(busId); bus.setCantidadAsientos(5);
        Localidad locOrigen = new Localidad(10L, "Montevideo", TipoDepartamento.MONTEVIDEO);
        Localidad locDestino = new Localidad(20L, "Durazno", TipoDepartamento.DURAZNO);

        when(omnibusRepository.findByIdAndActivoTrue(busId))
                .thenReturn(Optional.of(bus));
        when(localidadRepository.findById(10L))
                .thenReturn(Optional.of(locOrigen));
        when(localidadRepository.findById(20L))
                .thenReturn(Optional.of(locDestino));

        when(movimientoOmnibusRepository
                .findByOmnibusIdAndFechaFinGreaterThanEqualAndFechaInicioLessThanEqual(
                        anyLong(), any(), any()))
                .thenReturn(Collections.emptyList());


        MovimientoOmnibus ultimo = new MovimientoOmnibus();
        ultimo.setDestino(locOrigen);

        when(movimientoOmnibusRepository
                .findFirstByOmnibusIdAndTipoInAndFechaFinBeforeOrderByFechaFinDesc(
                        anyLong(), anyList(), any()))
                .thenReturn(Optional.of(ultimo));

        MovimientoOmnibus futuro = new MovimientoOmnibus();
        futuro.setId(55L);
        futuro.setFechaInicio(LocalDateTime.of(2025, 7, 21, 9, 30));
        Localidad origenFuturo = new Localidad(30L, "Canelones", TipoDepartamento.CANELONES);
        futuro.setOrigen(origenFuturo);


        when(movimientoOmnibusRepository
                .findByOmnibusIdAndTipoInAndFechaInicioAfterAndOrigenIdNotOrderByFechaInicioAsc(
                        eq(busId),
                        anyList(),
                        eq(llegada),
                        eq(locDestino.getId())
                ))
                .thenReturn(List.of(futuro));

        WarningException ex = assertThrows(
                WarningException.class,
                () -> service.altaViaje(dto)
        );

        DateTimeFormatter fmt = DateTimeFormatter
                .ofPattern("d 'de' MMMM 'de' yyyy 'a las' HH:mm", new Locale("es","ES"));
        String fechaFormateada = futuro.getFechaInicio().format(fmt);

        String msg = ex.getMessage();
        assertTrue(msg.contains("Atención: el siguiente viaje (ID 55) inicia el " + fechaFormateada));
        assertTrue(msg.contains("en 'Canelones', y su origen no coincide con el destino de este viaje."));
    }

    @Test
    void testAltaViajeParadasNoConsecutivas() {
        AltaViajeDto dto = AltaViajeDto.builder()
                .omnibusId(1L)
                .origenId(10L)
                .destinoId(20L)
                .fechaHoraSalida(LocalDateTime.now().plusDays(1))
                .fechaHoraLlegada(LocalDateTime.now().plusDays(1).plusHours(1))
                .precio(BigDecimal.ONE)
                .confirm(true)
                .paradas(List.of(
                        new AltaParadaDto(10L, 1),
                        new AltaParadaDto(20L, 3)
                ))
                .build();

        Localidad locUltimoDestino = new Localidad();
        locUltimoDestino.setId(10L);
        locUltimoDestino.setNombre("Mercedes");
        locUltimoDestino.setDepartamento(TipoDepartamento.SORIANO);

        MovimientoOmnibus ultimo = new MovimientoOmnibus();
        ultimo.setDestino(locUltimoDestino);

        when(omnibusRepository.findByIdAndActivoTrue(anyLong()))
                .thenReturn(Optional.of(new Omnibus()));
        when(localidadRepository.findById(anyLong()))
                .thenReturn(Optional.of(new Localidad()));
        lenient().when(movimientoOmnibusRepository.findByOmnibusIdAndFechaFinGreaterThanEqualAndFechaInicioLessThanEqual(anyLong(), any(), any()))
                .thenReturn(Collections.emptyList());
        when(movimientoOmnibusRepository
                .findFirstByOmnibusIdAndTipoInAndFechaFinBeforeOrderByFechaFinDesc(
                        anyLong(), anyList(), any()))
                .thenReturn(Optional.of(ultimo));

        BusinessException ex = assertThrows(
                BusinessException.class,
                () -> service.altaViaje(dto)
        );
        assertEquals(
                "Los números de orden de las paradas deben ser consecutivos de 1 a 2",
                ex.getMessage()
        );
    }

    @Test
    void testAltaViajePrimeraParadaNoCoincideConOrigen() {
        List<AltaParadaDto> paradas = List.of(
                new AltaParadaDto(99L, 1),
                new AltaParadaDto(20L, 2)
        );
        AltaViajeDto dto = AltaViajeDto.builder()
                .omnibusId(1L)
                .origenId(10L)
                .destinoId(20L)
                .fechaHoraSalida(LocalDateTime.now().plusDays(1))
                .fechaHoraLlegada(LocalDateTime.now().plusDays(1).plusHours(1))
                .precio(BigDecimal.ONE)
                .confirm(true)
                .paradas(paradas)
                .build();

        Localidad locUltimoDestino = new Localidad();
        locUltimoDestino.setId(10L);
        locUltimoDestino.setNombre("Mercedes");
        locUltimoDestino.setDepartamento(TipoDepartamento.SORIANO);

        MovimientoOmnibus ultimo = new MovimientoOmnibus();
        ultimo.setDestino(locUltimoDestino);

        when(omnibusRepository.findByIdAndActivoTrue(anyLong()))
                .thenReturn(Optional.of(new Omnibus()));
        when(localidadRepository.findById(anyLong()))
                .thenReturn(Optional.of(new Localidad()));
        lenient().when(movimientoOmnibusRepository.findByOmnibusIdAndFechaFinGreaterThanEqualAndFechaInicioLessThanEqual(anyLong(), any(), any()))
                .thenReturn(Collections.emptyList());
        when(movimientoOmnibusRepository
                .findFirstByOmnibusIdAndTipoInAndFechaFinBeforeOrderByFechaFinDesc(
                        anyLong(), anyList(), any()))
                .thenReturn(Optional.of(ultimo));

        BusinessException ex = assertThrows(
                BusinessException.class,
                () -> service.altaViaje(dto)
        );
        assertEquals(
                "La primera parada debe coincidir con la localidad de origen",
                ex.getMessage()
        );
    }

    @Test
    void testAltaViajeUltimaParadaNoCoincideConDestino() {
        List<AltaParadaDto> paradas = List.of(
                new AltaParadaDto(10L, 1),
                new AltaParadaDto(99L, 2)
        );
        AltaViajeDto dto = AltaViajeDto.builder()
                .omnibusId(1L)
                .origenId(10L)
                .destinoId(20L)
                .fechaHoraSalida(LocalDateTime.now().plusDays(1))
                .fechaHoraLlegada(LocalDateTime.now().plusDays(1).plusHours(1))
                .precio(BigDecimal.ONE)
                .confirm(true)
                .paradas(paradas)
                .build();

        Localidad locUltimoDestino = new Localidad();
        locUltimoDestino.setId(10L);
        locUltimoDestino.setNombre("Mercedes");
        locUltimoDestino.setDepartamento(TipoDepartamento.SORIANO);

        MovimientoOmnibus ultimo = new MovimientoOmnibus();
        ultimo.setDestino(locUltimoDestino);

        when(omnibusRepository.findByIdAndActivoTrue(anyLong()))
                .thenReturn(Optional.of(new Omnibus()));
        when(localidadRepository.findById(anyLong()))
                .thenReturn(Optional.of(new Localidad()));
        lenient().when(movimientoOmnibusRepository.findByOmnibusIdAndFechaFinGreaterThanEqualAndFechaInicioLessThanEqual(anyLong(), any(), any()))
                .thenReturn(Collections.emptyList());
        when(movimientoOmnibusRepository
                .findFirstByOmnibusIdAndTipoInAndFechaFinBeforeOrderByFechaFinDesc(
                        anyLong(), anyList(), any()))
                .thenReturn(Optional.of(ultimo));

        BusinessException ex = assertThrows(
                BusinessException.class,
                () -> service.altaViaje(dto)
        );
        assertEquals(
                "La última parada debe coincidir con la localidad de destino",
                ex.getMessage()
        );
    }

    @Test
    void testAltaViajeParadaIntermediaInvalida() {
        List<AltaParadaDto> paradas = List.of(
                new AltaParadaDto(10L, 1),
                new AltaParadaDto(40L, 2),
                new AltaParadaDto(50L, 3),
                new AltaParadaDto(40L, 4)
        );

        AltaViajeDto dto = AltaViajeDto.builder()
                .omnibusId(1L)
                .origenId(10L)
                .destinoId(40L)
                .fechaHoraSalida(LocalDateTime.now().plusDays(1))
                .fechaHoraLlegada(LocalDateTime.now().plusDays(1).plusHours(2))
                .precio(BigDecimal.ONE)
                .confirm(true)
                .paradas(paradas)
                .build();

        Localidad locUltimoDestino = new Localidad();
        locUltimoDestino.setId(10L);
        locUltimoDestino.setNombre("Mercedes");
        locUltimoDestino.setDepartamento(TipoDepartamento.SORIANO);

        MovimientoOmnibus ultimo = new MovimientoOmnibus();
        ultimo.setDestino(locUltimoDestino);

        when(omnibusRepository.findByIdAndActivoTrue(anyLong()))
                .thenReturn(Optional.of(new Omnibus()));
        when(localidadRepository.findById(anyLong()))
                .thenReturn(Optional.of(new Localidad()));
        lenient().when(movimientoOmnibusRepository.findByOmnibusIdAndFechaFinGreaterThanEqualAndFechaInicioLessThanEqual(anyLong(), any(), any()))
                .thenReturn(Collections.emptyList());
        when(movimientoOmnibusRepository
                .findFirstByOmnibusIdAndTipoInAndFechaFinBeforeOrderByFechaFinDesc(
                        anyLong(), anyList(), any()))
                .thenReturn(Optional.of(ultimo));

        BusinessException ex = assertThrows(
                BusinessException.class,
                () -> service.altaViaje(dto)
        );
        assertEquals(
                "Una misma localidad no puede aparecer más de una vez entre las paradas del viaje",
                ex.getMessage()
        );
    }

    @Test
    void testBuscarViajesDisponibles() {
        LocalDateTime now = LocalDateTime.of(2025,6,26,15,30);

        Viaje v = new Viaje();
        v.setId(99L);
        v.setPrecio(BigDecimal.valueOf(90));
        v.setFechaHoraSalida(LocalDateTime.of(2025,6,27,8,0));

        Parada pA = new Parada();
        pA.setOrden(1);
        pA.setLocalidad(new Localidad(1L,"A", TipoDepartamento.SORIANO));
        pA.setHoraProgramada(LocalDateTime.of(2025,6,27,8,0));

        Parada pB = new Parada();
        pB.setOrden(2);
        pB.setLocalidad(new Localidad(2L,"B", TipoDepartamento.TACUAREMBO));
        pB.setHoraProgramada(LocalDateTime.of(2025,6,27,9,0));

        Parada pC = new Parada();
        pC.setOrden(3);
        pC.setLocalidad(new Localidad(3L,"C", TipoDepartamento.CERRO_LARGO));
        pC.setHoraProgramada(LocalDateTime.of(2025,6,27,10,0));

        v.setParadas(List.of(pA,pB,pC));
        v.setCantidadPasajesVendibles(5);

        ViajeAsiento a1 = new ViajeAsiento();
        a1.setEstado(TipoEstadoAsiento.RESERVADO);
        ViajeAsiento a2 = new ViajeAsiento();
        a2.setEstado(TipoEstadoAsiento.CONFIRMADO);
        ViajeAsiento a3 = new ViajeAsiento();
        a3.setEstado(TipoEstadoAsiento.DISPONIBLE);
        v.setAsientos(List.of(a1,a2,a3));

        Page<Viaje> pageViajes = new PageImpl<>(List.of(v));
        when(viajeRepository.buscarViajesDisponiblesConFiltros(
                anyLong(), anyLong(), any(), any(), anyInt(), any(), any()))
                .thenReturn(pageViajes);

        try (var mockedStatic = Mockito.mockStatic(LocalDateTime.class, CALLS_REAL_METHODS)) {
            mockedStatic.when(LocalDateTime::now).thenReturn(now);

            FiltroBusquedaViajeDisponibleDto filtro = new FiltroBusquedaViajeDisponibleDto();
            filtro.setFechaViaje(now.toLocalDate());
            filtro.setIdLocalidadOrigen(1L);
            filtro.setIdLocalidadDestino(2L);
            filtro.setCantidadPasajes(3);

            Pageable pg = PageRequest.of(0, 10);

            when(viajeRepository.buscarViajesDisponiblesConFiltros(
                    anyLong(),
                    anyLong(),
                    any(LocalDateTime.class),
                    any(LocalDateTime.class),
                    anyInt(),
                    any(TipoEstadoAsiento.class),
                    any(Pageable.class)
            )).thenReturn(pageViajes);

            Page<ViajeDisponibleDto> resultado = service.buscarViajesDisponibles(filtro, pg);
            assertThat(resultado).hasSize(1);
            ViajeDisponibleDto dto = resultado.getContent().getFirst();
            assertThat(dto.getAsientosDisponibles()).isEqualTo(3);
            assertThat(dto.getPrecioEstimado()).isEqualByComparingTo("45.00");
            assertThat(dto.getOrigen()).isEqualTo("SORIANO - A");
            assertThat(dto.getDestino()).isEqualTo("TACUAREMBO - B");

            verify(viajeRepository).buscarViajesDisponiblesConFiltros(
                    anyLong(), anyLong(), any(), any(), anyInt(), any(), any());
        }
    }

    @Test
    void testBuscarViajesConFiltros() {
        Viaje v = new Viaje();
        v.setId(123L);
        v.setCantidadPasajesVendibles(8);
        v.setVentaDisponible(true);
        v.setPrecio(BigDecimal.valueOf(120));

        Omnibus bus = new Omnibus();
        bus.setId(77L);
        MovimientoOmnibus mov = new MovimientoOmnibus();
        mov.setOmnibus(bus);
        v.setMovimiento(mov);

        Parada p1 = new Parada();
        p1.setOrden(1);
        p1.setLocalidad(new Localidad(10L, "A", TipoDepartamento.MONTEVIDEO));
        p1.setHoraProgramada(LocalDateTime.of(2025,6,28,7,0));
        Parada p2 = new Parada();
        p2.setOrden(2);
        p2.setLocalidad(new Localidad(20L, "B", TipoDepartamento.CANELONES));
        p2.setHoraProgramada(LocalDateTime.of(2025,6,28,8,0));
        Parada p3 = new Parada();
        p3.setOrden(3);
        p3.setLocalidad(new Localidad(30L, "C", TipoDepartamento.ROCHA));
        p3.setHoraProgramada(LocalDateTime.of(2025,6,28,9,0));
        v.setParadas(List.of(p1, p2, p3));

        ViajeAsiento a1 = new ViajeAsiento(); a1.setEstado(TipoEstadoAsiento.CONFIRMADO);
        ViajeAsiento a2 = new ViajeAsiento(); a2.setEstado(TipoEstadoAsiento.RESERVADO);
        ViajeAsiento a3 = new ViajeAsiento(); a3.setEstado(TipoEstadoAsiento.DISPONIBLE);
        v.setAsientos(List.of(a1, a2, a3));

        Page<Viaje> page = new PageImpl<>(List.of(v));
        when(viajeRepository.buscarViajesConFiltros(
                anyLong(), anyLong(), anyLong(),
                any(), any(), any(Pageable.class))
        ).thenReturn(page);

        FiltroBusquedaViajeDto filtro = new FiltroBusquedaViajeDto();
        filtro.setOmnibusId(77L);
        filtro.setLocalidadOrigenId(10L);
        filtro.setLocalidadDestinoId(30L);
        filtro.setFechaDesde(LocalDateTime.of(2025,6,28,6,0));
        filtro.setFechaHasta(LocalDateTime.of(2025,6,28,9,0));

        Page<ViajeDto> resultado = service.buscarViajes(filtro, PageRequest.of(0, 1));

        assertThat(resultado).hasSize(1);
        ViajeDto dto = resultado.getContent().getFirst();
        assertThat(dto.getId()).isEqualTo(123L);
        assertThat(dto.getOmnibusId()).isEqualTo(77L);
        assertThat(dto.getNombreLocalidadOrigen()).isEqualTo("MONTEVIDEO - A");
        assertThat(dto.getNombreLocalidadDestino()).isEqualTo("ROCHA - C");
        assertThat(dto.getAsientosDisponibles()).isEqualTo(6);
        assertThat(dto.isVentaDisponible()).isTrue();
        assertThat(dto.getPrecioPorTramo()).isEqualByComparingTo("60.00");

        verify(viajeRepository).buscarViajesConFiltros(
                eq(77L), eq(10L), eq(30L),
                eq(LocalDateTime.of(2025,6,28,6,0)), eq(LocalDateTime.of(2025,6,28, 9,0)),
                any(Pageable.class)
        );
    }

    @Test
    void testBuscarViajesConFiltrosSinLocalidades() {
        Viaje v = new Viaje();
        v.setId(123L);
        v.setCantidadPasajesVendibles(8);
        v.setVentaDisponible(true);
        v.setPrecio(BigDecimal.valueOf(120));

        Omnibus bus = new Omnibus();
        bus.setId(77L);
        MovimientoOmnibus mov = new MovimientoOmnibus();
        mov.setOmnibus(bus);
        v.setMovimiento(mov);

        Parada p1 = new Parada();
        p1.setOrden(1);
        p1.setLocalidad(new Localidad(10L, "A", TipoDepartamento.MONTEVIDEO));
        p1.setHoraProgramada(LocalDateTime.of(2025,6,28,7,0));
        Parada p2 = new Parada();
        p2.setOrden(2);
        p2.setLocalidad(new Localidad(20L, "B", TipoDepartamento.CANELONES));
        p2.setHoraProgramada(LocalDateTime.of(2025,6,28,8,0));
        Parada p3 = new Parada();
        p3.setOrden(3);
        p3.setLocalidad(new Localidad(30L, "C", TipoDepartamento.ROCHA));
        p3.setHoraProgramada(LocalDateTime.of(2025,6,28,9,0));
        v.setParadas(List.of(p1, p2, p3));

        ViajeAsiento a1 = new ViajeAsiento(); a1.setEstado(TipoEstadoAsiento.CONFIRMADO);
        ViajeAsiento a2 = new ViajeAsiento(); a2.setEstado(TipoEstadoAsiento.RESERVADO);
        ViajeAsiento a3 = new ViajeAsiento(); a3.setEstado(TipoEstadoAsiento.DISPONIBLE);
        v.setAsientos(List.of(a1, a2, a3));

        Page<Viaje> page = new PageImpl<>(List.of(v));
        when(viajeRepository.buscarViajesConFiltros(
                anyLong(), isNull(Long.class), isNull(Long.class),
                any(), any(), any(Pageable.class))
        ).thenReturn(page);

        FiltroBusquedaViajeDto filtro = new FiltroBusquedaViajeDto();
        filtro.setOmnibusId(77L);
        filtro.setFechaDesde(LocalDateTime.of(2025,6,28,6,0));
        filtro.setFechaHasta(LocalDateTime.of(2025,6,28,9,0));

        Page<ViajeDto> resultado = service.buscarViajes(filtro, PageRequest.of(0, 1));

        assertThat(resultado).hasSize(1);
        ViajeDto dto = resultado.getContent().getFirst();
        assertThat(dto.getId()).isEqualTo(123L);
        assertThat(dto.getOmnibusId()).isEqualTo(77L);
        assertThat(dto.getNombreLocalidadOrigen()).isEqualTo("MONTEVIDEO - A");
        assertThat(dto.getNombreLocalidadDestino()).isEqualTo("ROCHA - C");
        assertThat(dto.getAsientosDisponibles()).isEqualTo(6);
        assertThat(dto.isVentaDisponible()).isTrue();
        assertThat(dto.getPrecioPorTramo()).isEqualByComparingTo("60.00");

        verify(viajeRepository).buscarViajesConFiltros(
                eq(77L), isNull(Long.class), isNull(Long.class),
                eq(LocalDateTime.of(2025,6,28,6,0)), eq(LocalDateTime.of(2025,6,28, 9,0)),
                any(Pageable.class)
        );
    }

    @Test
    void testObtenerDetalleViajeCompleto() {
        Long viajeId = 555L;
        Omnibus bus = new Omnibus();
        bus.setId(42L);
        bus.setMatricula("ABC-1234");
        MovimientoOmnibus mov = new MovimientoOmnibus();
        mov.setOmnibus(bus);

        Localidad oriLoc = new Localidad(100L, "OrigDept", TipoDepartamento.MONTEVIDEO);
        Localidad destLoc = new Localidad(200L, "DestDept", TipoDepartamento.CANELONES);
        mov.setOrigen(oriLoc);
        mov.setDestino(destLoc);

        Viaje viaje = new Viaje();
        viaje.setId(viajeId);
        viaje.setMovimiento(mov);
        viaje.setFechaHoraSalida(LocalDateTime.of(2025, 7, 1, 8, 0));
        viaje.setFechaHoraLlegada(LocalDateTime.of(2025, 7, 1, 12, 0));
        viaje.setPrecio(BigDecimal.valueOf(120));
        viaje.setCantidadPasajesVendibles(4);
        viaje.setVentaDisponible(true);

        Parada p1 = new Parada();
        p1.setOrden(1);
        p1.setLocalidad(oriLoc);
        p1.setHoraProgramada(viaje.getFechaHoraSalida());

        Parada p2 = new Parada();
        p2.setOrden(2);
        p2.setLocalidad(destLoc);
        p2.setHoraProgramada(viaje.getFechaHoraLlegada().minusHours(2));

        Parada p3 = new Parada();
        p3.setOrden(3);
        p3.setLocalidad(destLoc);
        p3.setHoraProgramada(viaje.getFechaHoraLlegada());

        viaje.setParadas(List.of(p1, p2, p3));

        Asiento asiento1 = new Asiento();
        asiento1.setNumero(1);
        Asiento asiento2 = new Asiento();
        asiento2.setNumero(2);
        Asiento asiento3 = new Asiento();
        asiento3.setNumero(3);
        Asiento asiento4 = new Asiento();
        asiento4.setNumero(4);

        ViajeAsiento va1 = new ViajeAsiento();
        va1.setAsiento(asiento1);
        va1.setEstado(TipoEstadoAsiento.RESERVADO);

        ViajeAsiento va2 = new ViajeAsiento();
        va2.setAsiento(asiento2);
        va2.setEstado(TipoEstadoAsiento.CONFIRMADO);

        ViajeAsiento va3 = new ViajeAsiento();
        va3.setAsiento(asiento3);
        va3.setEstado(TipoEstadoAsiento.CONFIRMADO);

        ViajeAsiento va4 = new ViajeAsiento();
        va4.setAsiento(asiento4);
        va4.setEstado(TipoEstadoAsiento.DISPONIBLE);
        viaje.setAsientos(List.of(va1, va2, va3, va4));

        when(viajeRepository.findById(viajeId)).thenReturn(Optional.of(viaje));

        DetalleViajeDto dto = service.obtenerDetalleViaje(viajeId);

        assertThat(dto.getId()).isEqualTo(viajeId);
        assertThat(dto.getOmnibusId()).isEqualTo(42L);
        assertThat(dto.getOmnibusMatricula()).isEqualTo("ABC-1234");
        assertThat(dto.getFechaHoraSalida()).isEqualTo(viaje.getFechaHoraSalida());
        assertThat(dto.getFechaHoraLlegada()).isEqualTo(viaje.getFechaHoraLlegada());
        assertThat(dto.getPrecio()).isEqualByComparingTo("120");
        assertThat(dto.getPrecioPorTramo()).isEqualByComparingTo("60");
        assertThat(dto.getCantidadPasajesVendibles()).isEqualTo(4);

        assertThat(dto.getCantidadAsientosDisponibles()).isEqualTo(1);
        assertThat(dto.getCantidadAsientosReservados()).isEqualTo(1);
        assertThat(dto.getCantidadAsientosVendidos()).isEqualTo(2);
        assertThat(dto.isVentaDisponible()).isTrue();
        assertThat(dto.getLocalidadOrigenId()).isEqualTo(100L);
        assertThat(dto.getNombreLocalidadOrigen()).isEqualTo(oriLoc.getNombreDepartamento());
        assertThat(dto.getLocalidadDestinoId()).isEqualTo(200L);
        assertThat(dto.getNombreLocalidadDestino()).isEqualTo(destLoc.getNombreDepartamento());

        assertThat(dto.getParadas()).hasSize(3);
        assertThat(dto.getParadas().get(0).getOrden()).isEqualTo(1);
        assertThat(dto.getParadas().get(1).getOrden()).isEqualTo(2);
        assertThat(dto.getParadas().get(2).getOrden()).isEqualTo(3);

        assertThat(dto.getAsientos()).hasSize(4);
        assertThat(dto.getAsientos().stream().filter(a -> a.getEstado().equals("DISPONIBLE"))).hasSize(1);

        verify(viajeRepository).findById(viajeId);
    }

    @Test
    void testObtenerParadasPorViaje() {
        Long viajeId = 77L;

        Viaje viaje = new Viaje();
        viaje.setId(viajeId);

        Localidad loc1 = new Localidad(10L, "LocUno", TipoDepartamento.MONTEVIDEO);
        Localidad loc2 = new Localidad(20L, "LocDos", TipoDepartamento.CANELONES);

        Parada p1 = new Parada();
        p1.setOrden(1);
        p1.setLocalidad(loc1);
        p1.setHoraProgramada(LocalDateTime.of(2025, 8, 15, 9, 0));

        Parada p2 = new Parada();
        p2.setOrden(2);
        p2.setLocalidad(loc2);
        p2.setHoraProgramada(LocalDateTime.of(2025, 8, 15, 11, 30));

        viaje.setParadas(List.of(p1, p2));

        when(viajeRepository.findById(viajeId)).thenReturn(Optional.of(viaje));

        List<ParadaDto> resultado = service.obtenerParadasPorViaje(viajeId);

        assertThat(resultado).hasSize(2);

        verify(viajeRepository).findById(viajeId);
    }

    @Test
    void testReasignarOmnibusViajeNoExiste() {
        when(viajeRepository.findById(42L)).thenReturn(Optional.empty());

        EntityNotFoundException ex = assertThrows(
                EntityNotFoundException.class,
                () -> service.reasignarOmnibus(42L, new ReasignarRequestDto(1L, true))
        );
        assertEquals("Viaje no existe", ex.getMessage());
        verify(viajeRepository).findById(42L);
    }

    @Test
    void testReasignarOmnibusViajeIniciado() {
        Viaje viaje = mock(Viaje.class);
        when(viajeRepository.findById(1L)).thenReturn(Optional.of(viaje));
        when(viaje.getFechaHoraSalida()).thenReturn(LocalDateTime.now().minusMinutes(1));

        BusinessException ex = assertThrows(
                BusinessException.class,
                () -> service.reasignarOmnibus(1L, new ReasignarRequestDto(2L, true))
        );
        assertEquals("No se puede reasignar un viaje iniciado", ex.getMessage());
    }

    @Test
    void testReasignarOmnibusMismoBus() {
        Viaje viaje = new Viaje();
        MovimientoOmnibus mov = new MovimientoOmnibus();
        Omnibus bus = new Omnibus();
        bus.setId(5L);
        mov.setOmnibus(bus);
        viaje.setMovimiento(mov);
        viaje.setFechaHoraSalida(LocalDateTime.now().plusHours(1));
        when(viajeRepository.findById(1L)).thenReturn(Optional.of(viaje));
        when(omnibusRepository.findByIdAndActivoTrue(5L)).thenReturn(Optional.of(bus));

        BusinessException ex = assertThrows(
                BusinessException.class,
                () -> service.reasignarOmnibus(1L, new ReasignarRequestDto(5L, true))
        );
        assertEquals("El bus ya esta asignado al viaje indicado", ex.getMessage());
    }

    @Test
    void testReasignarOmnibusSinCapacidad() {
        Viaje viaje = new Viaje();
        viaje.setFechaHoraSalida(LocalDateTime.now().plusHours(1));
        MovimientoOmnibus mov = new MovimientoOmnibus();
        Omnibus ant = new Omnibus();
        ant.setId(1L);
        mov.setOmnibus(ant);
        viaje.setMovimiento(mov);

        ViajeAsiento a1 = new ViajeAsiento();
        a1.setEstado(TipoEstadoAsiento.RESERVADO);
        ViajeAsiento a2 = new ViajeAsiento();
        a2.setEstado(TipoEstadoAsiento.CONFIRMADO);
        ViajeAsiento a3 = new ViajeAsiento();
        a3.setEstado(TipoEstadoAsiento.RESERVADO);
        ViajeAsiento a4 = new ViajeAsiento();
        a4.setEstado(TipoEstadoAsiento.CONFIRMADO);
        ViajeAsiento a5 = new ViajeAsiento();
        a5.setEstado(TipoEstadoAsiento.CONFIRMADO);

        viaje.setAsientos(List.of(a1,a2,a3,a4,a5));

        Omnibus nuevo = new Omnibus();
        nuevo.setId(2L);
        nuevo.setCantidadAsientos(4);

        when(viajeRepository.findById(1L)).thenReturn(Optional.of(viaje));
        when(omnibusRepository.findByIdAndActivoTrue(2L)).thenReturn(Optional.of(nuevo));

        BusinessException ex = assertThrows(
                BusinessException.class,
                () -> service.reasignarOmnibus(1L, new ReasignarRequestDto(2L, true))
        );
        assertEquals("No hay capacidad suficiente en el ómnibus nuevo", ex.getMessage());
    }

    @Test
    void testReasignarOmnibusHaySolapamiento() {
        Viaje viaje = new Viaje();
        viaje.setFechaHoraSalida(LocalDateTime.now().plusDays(1));
        viaje.setFechaHoraLlegada(LocalDateTime.now().plusDays(1).plusHours(2));
        MovimientoOmnibus mov = new MovimientoOmnibus();
        Omnibus ant = new Omnibus();
        ant.setId(1L);
        mov.setOmnibus(ant);
        viaje.setMovimiento(mov);

        ViajeAsiento a1 = new ViajeAsiento();
        a1.setEstado(TipoEstadoAsiento.RESERVADO);
        ViajeAsiento a2 = new ViajeAsiento();
        a2.setEstado(TipoEstadoAsiento.CONFIRMADO);
        ViajeAsiento a3 = new ViajeAsiento();
        a3.setEstado(TipoEstadoAsiento.DISPONIBLE);

        viaje.setAsientos(List.of(a1,a2,a3));

        Omnibus nuevo = new Omnibus();
        nuevo.setId(2L);
        nuevo.setCantidadAsientos(10);

        when(viajeRepository.findById(1L)).thenReturn(Optional.of(viaje));
        when(omnibusRepository.findByIdAndActivoTrue(2L)).thenReturn(Optional.of(nuevo));
        when(movimientoOmnibusRepository
                .findByOmnibusIdAndFechaFinGreaterThanEqualAndFechaInicioLessThanEqual(
                        eq(2L), eq(viaje.getFechaHoraSalida()), eq(viaje.getFechaHoraLlegada()))
        ).thenReturn(List.of(new MovimientoOmnibus()));

        BusinessException ex = assertThrows(
                BusinessException.class,
                () -> service.reasignarOmnibus(1L, new ReasignarRequestDto(2L, true))
        );
        assertEquals("El nuevo ómnibus tiene otro viaje o mantenimiento en ese rango de fechas.", ex.getMessage());
    }

    @Test
    void testReasignarOmnibusOrigenInvalido() {
        Viaje viaje = new Viaje();
        viaje.setFechaHoraSalida(LocalDateTime.now().plusHours(5));
        viaje.setFechaHoraLlegada(LocalDateTime.now().plusHours(7));
        MovimientoOmnibus mov = new MovimientoOmnibus();
        Omnibus ant = new Omnibus();
        ant.setId(1L);
        mov.setOmnibus(ant);
        viaje.setMovimiento(mov);

        ViajeAsiento a1 = new ViajeAsiento();
        a1.setEstado(TipoEstadoAsiento.RESERVADO);
        ViajeAsiento a2 = new ViajeAsiento();
        a2.setEstado(TipoEstadoAsiento.CONFIRMADO);
        ViajeAsiento a3 = new ViajeAsiento();
        a3.setEstado(TipoEstadoAsiento.DISPONIBLE);

        viaje.setAsientos(List.of(a1,a2,a3));

        Localidad oriViaje = new Localidad();
        oriViaje.setId(10L);

        Localidad destViaje = new Localidad();
        destViaje.setId(20L);

        Parada paradaOri = new Parada(1L, 1, viaje.getFechaHoraSalida(), viaje, oriViaje);
        Parada paradaDest = new Parada(2L, 2, viaje.getFechaHoraLlegada(), viaje, destViaje);

        viaje.setParadas(new LinkedList<>(List.of(paradaOri, paradaDest)));
        when(viajeRepository.findById(1L)).thenReturn(Optional.of(viaje));

        Omnibus nuevo = new Omnibus(); nuevo.setId(2L); nuevo.setCantidadAsientos(10);
        Localidad origenUlt = new Localidad();
        origenUlt.setId(99L);
        origenUlt.setNombre("Pando");

        MovimientoOmnibus ultimo = new MovimientoOmnibus();
        ultimo.setDestino(origenUlt);

        when(omnibusRepository.findByIdAndActivoTrue(2L)).thenReturn(Optional.of(nuevo));
        when(movimientoOmnibusRepository.findByOmnibusIdAndFechaFinGreaterThanEqualAndFechaInicioLessThanEqual(
                anyLong(), any(), any())).thenReturn(Collections.emptyList());
        when(movimientoOmnibusRepository.findFirstByOmnibusIdAndTipoInAndFechaFinBeforeOrderByFechaFinDesc(
                anyLong(), anyList(), any())).thenReturn(Optional.of(ultimo));

        BusinessException ex = assertThrows(
                BusinessException.class,
                () -> service.reasignarOmnibus(1L, new ReasignarRequestDto(2L, true))
        );
        assertTrue(ex.getMessage().contains("Origen inválido: el nuevo ómnibus viene de 'Pando'"));
    }

    @Test
    void testReasignarOmnibusWarningSinConfirm() {
        Viaje viaje = new Viaje();
        viaje.setFechaHoraSalida(LocalDateTime.of(2025,7,20,10,0));
        viaje.setFechaHoraLlegada(viaje.getFechaHoraSalida().plusHours(2));

        MovimientoOmnibus mov = new MovimientoOmnibus();
        mov.setOmnibus(new Omnibus(){ { setId(1L); setCantidadAsientos(5);} });
        viaje.setMovimiento(mov);

        ViajeAsiento a1 = new ViajeAsiento();
        a1.setEstado(TipoEstadoAsiento.RESERVADO);
        ViajeAsiento a2 = new ViajeAsiento();
        a2.setEstado(TipoEstadoAsiento.CONFIRMADO);
        ViajeAsiento a3 = new ViajeAsiento();
        a3.setEstado(TipoEstadoAsiento.DISPONIBLE);

        viaje.setAsientos(List.of(a1,a2,a3));

        Localidad oriViaje = new Localidad();
        oriViaje.setId(10L);

        Localidad destViaje = new Localidad();
        destViaje.setId(30L);

        Parada paradaOri = new Parada(1L, 1, viaje.getFechaHoraSalida(), viaje, oriViaje);
        Parada paradaDest = new Parada(2L, 2, viaje.getFechaHoraLlegada(), viaje, destViaje);

        viaje.setParadas(new LinkedList<>(List.of(paradaOri, paradaDest)));
        when(viajeRepository.findById(1L)).thenReturn(Optional.of(viaje));

        Omnibus nuevo = new Omnibus();
        nuevo.setId(2L);
        nuevo.setCantidadAsientos(5);

        when(omnibusRepository.findByIdAndActivoTrue(2L)).thenReturn(Optional.of(nuevo));
        when(movimientoOmnibusRepository.findByOmnibusIdAndFechaFinGreaterThanEqualAndFechaInicioLessThanEqual(
                anyLong(), any(), any())).thenReturn(Collections.emptyList());
        when(movimientoOmnibusRepository.findFirstByOmnibusIdAndTipoInAndFechaFinBeforeOrderByFechaFinDesc(
                anyLong(), anyList(), any())).thenReturn(Optional.of(new MovimientoOmnibus(){{
            setDestino(new Localidad(10L,"Mdeo",TipoDepartamento.MONTEVIDEO));
        }}));

        MovimientoOmnibus futuro = new MovimientoOmnibus();
        futuro.setId(55L);
        futuro.setFechaInicio(LocalDateTime.of(2025,7,21,9,30));
        futuro.setOrigen(new Localidad(30L,"Canelones",TipoDepartamento.CANELONES));

        when(movimientoOmnibusRepository.findByOmnibusIdAndTipoInAndFechaInicioAfterAndOrigenIdNotOrderByFechaInicioAsc(
                eq(2L), anyList(), eq(viaje.getFechaHoraLlegada()), eq(30L)))
                .thenReturn(List.of(futuro));

        WarningException wex = assertThrows(
                WarningException.class,
                () -> service.reasignarOmnibus(1L, new ReasignarRequestDto(2L, false))
        );
        assertTrue(wex.getMessage().contains("Atención: el siguiente viaje (ID 55) inicia"));
        assertTrue(wex.getMessage().contains("en 'Canelones'"));
    }

    @Test
    void testReasignarOmnibusExito() {
        Localidad oriViaje = new Localidad();
        oriViaje.setId(10L);

        Localidad destViaje = new Localidad();
        destViaje.setId(30L);

        Viaje viaje = new Viaje();
        viaje.setId(1L);
        viaje.setFechaHoraSalida(LocalDateTime.now().plusDays(1));
        viaje.setFechaHoraLlegada(viaje.getFechaHoraSalida().plusHours(2));

        Omnibus ant = new Omnibus();
        ant.setId(1L);

        List<Asiento> asientosViejos =  List.of(
                new Asiento(1L, 1,ant), new Asiento(2L, 2,ant), new Asiento(3L,3,ant)
        );

        ViajeAsiento a1 = new ViajeAsiento();
        a1.setEstado(TipoEstadoAsiento.RESERVADO);
        a1.setAsiento(asientosViejos.getFirst());
        ViajeAsiento a2 = new ViajeAsiento();
        a2.setEstado(TipoEstadoAsiento.CONFIRMADO);
        a2.setAsiento(asientosViejos.get(1));
        ViajeAsiento a3 = new ViajeAsiento();
        a3.setEstado(TipoEstadoAsiento.DISPONIBLE);
        a3.setAsiento(asientosViejos.getLast());
        viaje.setAsientos(new ArrayList<>(List.of(a1,a2,a3)));

        Pasaje p1 = new Pasaje();
        p1.setId(1L);
        p1.setViajeAsiento(a1);
        p1.setEstadoPasaje(TipoEstadoPasaje.PENDIENTE);

        Pasaje p2 = new Pasaje();
        p2.setId(1L);
        p2.setViajeAsiento(a3);
        p2.setEstadoPasaje(TipoEstadoPasaje.CONFIRMADO);

        Pasaje p3 = new Pasaje();
        p3.setId(1L);
        p3.setViajeAsiento(a3);
        p3.setEstadoPasaje(TipoEstadoPasaje.DEVUELTO);

        Parada paradaOri = new Parada(1L, 1, viaje.getFechaHoraSalida(), viaje, oriViaje);
        Parada paradaDest = new Parada(2L, 2, viaje.getFechaHoraLlegada(), viaje, destViaje);
        viaje.setParadas(new ArrayList<>(List.of(paradaOri, paradaDest)));

        MovimientoOmnibus movOrig = new MovimientoOmnibus();
        movOrig.setOmnibus(ant);
        movOrig.setFechaInicio(viaje.getFechaHoraSalida());
        movOrig.setFechaFin(viaje.getFechaHoraLlegada());
        movOrig.setOrigen(oriViaje);
        movOrig.setDestino(destViaje);
        viaje.setMovimiento(movOrig);

        when(viajeRepository.findById(1L)).thenReturn(Optional.of(viaje));

        Omnibus nuevo = new Omnibus();
        nuevo.setId(2L);
        nuevo.setCantidadAsientos(5);

        List<Asiento> asientosNuevos =  List.of(
                new Asiento(4L, 1, nuevo), new Asiento(5L, 2,nuevo), new Asiento(6L,3,nuevo)
        );

        Localidad oriViajeAnterior = new Localidad();
        oriViajeAnterior.setId(30L);

        MovimientoOmnibus ultimoMovNuevoBus = new MovimientoOmnibus();
        ultimoMovNuevoBus.setOmnibus(nuevo);
        ultimoMovNuevoBus.setFechaInicio(viaje.getFechaHoraSalida().minusHours(3));
        ultimoMovNuevoBus.setFechaFin(viaje.getFechaHoraSalida().minusHours(2));
        ultimoMovNuevoBus.setOrigen(oriViajeAnterior);
        ultimoMovNuevoBus.setDestino(oriViaje);

        when(omnibusRepository.findByIdAndActivoTrue(2L)).thenReturn(Optional.of(nuevo));
        when(movimientoOmnibusRepository.findByOmnibusIdAndFechaFinGreaterThanEqualAndFechaInicioLessThanEqual(
                anyLong(), any(), any())).thenReturn(Collections.emptyList());
        when(movimientoOmnibusRepository.findFirstByOmnibusIdAndTipoInAndFechaFinBeforeOrderByFechaFinDesc(
                anyLong(), anyList(), any())).thenReturn(Optional.of(ultimoMovNuevoBus));

        when(movimientoOmnibusRepository.findByOmnibusIdAndTipoInAndFechaInicioAfterAndOrigenIdNotOrderByFechaInicioAsc(
                anyLong(), anyList(), any(), anyLong()))
                .thenReturn(Collections.emptyList());

        when(movimientoOmnibusRepository.save(any())).thenAnswer(i->i.getArgument(0));
        when(viajeRepository.save(any())).thenAnswer(i->i.getArgument(0));

        when(pasajeRepository.findByViajeId(1L)).thenReturn(new ArrayList<>(List.of(p1,p2,p3)));
        when(viajeAsientoRepository.findByViajeIdAndOmnibusId(1L,1L)).thenReturn(Collections.emptyList());
        when(asientoRepository.findByOmnibusId(2L)).thenReturn(asientosNuevos);
        when(viajeAsientoRepository.saveAll(anyList())).thenAnswer(i->i.getArgument(0));

        service.reasignarOmnibus(1L, new ReasignarRequestDto(2L, true));

        verify(movimientoOmnibusRepository).delete(movOrig);
        verify(compraService).notificarReasignacionOmnibus(any(), anyLong());
        verify(viajeRepository, atLeastOnce()).save(viaje);
    }
}
