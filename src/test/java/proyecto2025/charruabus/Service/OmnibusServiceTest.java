package proyecto2025.charruabus.Service;

import com.opencsv.exceptions.CsvValidationException;
import jakarta.persistence.EntityNotFoundException;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import org.hibernate.validator.internal.engine.path.PathImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;
import proyecto2025.charruabus.Dto.Bulk.BulkLineResult;
import proyecto2025.charruabus.Dto.Bulk.BulkResponseDto;
import proyecto2025.charruabus.Dto.Omnibus.*;
import proyecto2025.charruabus.Exception.OmnibusAlreadyExistsException;
import proyecto2025.charruabus.Exception.OmnibusHasFutureMovementsException;
import proyecto2025.charruabus.Helper.OmnibusCsvRepresentation;
import proyecto2025.charruabus.Model.Asiento;
import proyecto2025.charruabus.Model.Localidad;
import proyecto2025.charruabus.Model.MovimientoOmnibus;
import proyecto2025.charruabus.Model.Omnibus;
import proyecto2025.charruabus.Repository.AsientoRepository;
import proyecto2025.charruabus.Repository.LocalidadRepository;
import proyecto2025.charruabus.Repository.MovimientoOmnibusRepository;
import proyecto2025.charruabus.Repository.OmnibusRepository;
import proyecto2025.charruabus.Type.TipoDepartamento;
import proyecto2025.charruabus.Type.TipoMovimientoOmnibus;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OmnibusServiceTest {

    @Mock
    OmnibusRepository omnibusRepository;

    @Mock
    AsientoRepository asientoRepository;

    @Mock
    LocalidadRepository localidadRepository;

    @Mock
    MovimientoOmnibusRepository movimientoOmnibusRepository;

    @Mock
    private Validator validator;

    @Spy
    @InjectMocks
    OmnibusService service;

    @Captor
    ArgumentCaptor<List<Asiento>> asientosCaptor;

    @Captor
    ArgumentCaptor<MovimientoOmnibus> movimientoCaptor;

    @Captor
    ArgumentCaptor<Omnibus> omnibusCaptor;

    @Captor
    ArgumentCaptor<Long> idCaptor;

    AltaOmnibusDto dto;

    @BeforeEach
    void setup() {
        dto = AltaOmnibusDto.builder()
                .matricula("ABC-123")
                .cantidadAsientos(3)
                .localidadId(99L)
                .build();
    }

    @Test
    void testCrearOmnibusExito() {
        when(omnibusRepository.existsByMatricula("ABC-123")).thenReturn(false);

        Omnibus saved = Omnibus.builder()
                .id(1L)
                .matricula("ABC-123")
                .cantidadAsientos(3)
                .activo(true)
                .build();
        when(omnibusRepository.save(any())).thenReturn(saved);

        Localidad loc = Localidad.builder()
                .id(99L)
                .nombre("Montevideo")
                .departamento(TipoDepartamento.MONTEVIDEO)
                .build();
        when(localidadRepository.findById(99L)).thenReturn(Optional.of(loc));

        OmnibusDto resultado = service.crearOmnibus(dto);

        assertThat(resultado.getId()).isEqualTo(1L);
        assertThat(resultado.getMatricula()).isEqualTo("ABC-123");
        assertThat(resultado.getCapacidad()).isEqualTo(3);
        assertThat(resultado.getUbicacionActual()).isEqualTo(loc.getNombreDepartamento());
        assertThat(resultado.isActivo()).isTrue();

        verify(omnibusRepository).save(omnibusCaptor.capture());
        Omnibus guardado = omnibusCaptor.getValue();
        assertThat(guardado.getMatricula()).isEqualTo("ABC-123");
        assertThat(guardado.getCantidadAsientos()).isEqualTo(3);
        assertThat(guardado.isActivo()).isTrue();

        verify(asientoRepository).saveAll(asientosCaptor.capture());
        List<Asiento> asientos = asientosCaptor.getValue();
        assertThat(asientos).hasSize(3);
        IntStream.rangeClosed(1,3).forEach(i ->
                assertThat(asientos).extracting(Asiento::getNumero).contains(i)
        );
        asientos.forEach(a -> assertThat(a.getOmnibus()).isSameAs(saved));

        verify(movimientoOmnibusRepository).save(movimientoCaptor.capture());
        MovimientoOmnibus mov = movimientoCaptor.getValue();
        assertThat(mov.getOmnibus()).isSameAs(saved);
        assertThat(mov.getTipo()).isEqualTo(TipoMovimientoOmnibus.INICIAL);
        assertThat(mov.getOrigen()).isSameAs(loc);
        assertThat(mov.getDestino()).isSameAs(loc);
        assertThat(mov.getFechaInicio()).isNotNull();
        assertThat(mov.getFechaFin()).isNotNull();
    }

    @Test
    void testCrearOmnibusMatriculaExistente() {
        when(omnibusRepository.existsByMatricula("ABC-123")).thenReturn(true);

        assertThatThrownBy(() -> service.crearOmnibus(dto))
                .isInstanceOf(OmnibusAlreadyExistsException.class)
                .hasMessage("La matrícula ya está en uso: ABC-123");

        verifyNoMoreInteractions(omnibusRepository, asientoRepository, localidadRepository, movimientoOmnibusRepository);
    }

    @Test
    void testCrearOmnibusLocalidadNoEncontrada() {
        when(omnibusRepository.existsByMatricula("ABC-123")).thenReturn(false);
        Omnibus saved = Omnibus.builder().id(1L).build();
        when(omnibusRepository.save(any())).thenReturn(saved);

        when(localidadRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.crearOmnibus(dto))
                .isInstanceOf(EntityNotFoundException.class)
                .hasMessage("Localidad ID 99 no encontrada");

        verify(omnibusRepository).save(any());
        verify(asientoRepository).saveAll(anyList());
        verify(localidadRepository).findById(99L);
        verifyNoInteractions(movimientoOmnibusRepository);
    }

    @Test
    void testFindByIdWithAsientosExito() {
        Asiento a1 = Asiento.builder().id(11L).numero(1).build();
        Asiento a2 = Asiento.builder().id(12L).numero(2).build();
        Omnibus o = Omnibus.builder()
                .id(5L)
                .matricula("XYZ-789")
                .cantidadAsientos(2)
                .activo(true)
                .asientos(List.of(a1, a2))
                .build();
        when(omnibusRepository.findByIdFetchAsientos(5L))
                .thenReturn(Optional.of(o));

        Localidad destino = Localidad.builder()
                .id(7L).nombre("Montevideo").departamento(TipoDepartamento.MONTEVIDEO).build();

        MovimientoOmnibus mov = MovimientoOmnibus.builder()
                .destino(destino).build();
        lenient().when(movimientoOmnibusRepository
                        .findFirstByOmnibusIdAndTipoInAndFechaFinBeforeOrderByFechaFinDesc(
                                eq(5L), eq(OmnibusService.TIPOS_VIAJE), any(LocalDateTime.class)))
                .thenReturn(Optional.of(mov));

        OmnibusConAsientosDto dto = service.findByIdWithAsientos(5L);

        verify(omnibusRepository).findByIdFetchAsientos(idCaptor.capture());
        assertThat(idCaptor.getValue()).isEqualTo(5L);

        assertThat(dto.getId()).isEqualTo(5L);
        assertThat(dto.getMatricula()).isEqualTo("XYZ-789");
        assertThat(dto.getCapacidad()).isEqualTo(2);
        assertThat(dto.isActivo()).isTrue();

        assertThat(dto.getAsientos()).extracting("numero")
                .containsExactly(1, 2);
    }

    @Test
    void testFindByIdWithAsientosNoExiste() {
        when(omnibusRepository.findByIdFetchAsientos(7L))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.findByIdWithAsientos(7L))
                .isInstanceOf(EntityNotFoundException.class)
                .hasMessage("Ómnibus no encontrado: 7");

        verify(omnibusRepository).findByIdFetchAsientos(7L);
    }

    @Test
    void testBuscarOmnibusPorFiltroSinFechas() {
        FiltroBusquedaOmnibusDto filtro = FiltroBusquedaOmnibusDto.builder()
                .matricula("ABC")
                .minAsientos(2)
                .maxAsientos(5)
                .activo(true)
                .fechaHoraSalida(null)
                .fechaHoraLlegada(null)
                .build();
        Pageable pageable = PageRequest.of(0, 10);
        Omnibus o = Omnibus.builder()
                .id(1L)
                .matricula("ABC123")
                .cantidadAsientos(4)
                .activo(true)
                .build();
        Page<Omnibus> pagina = new PageImpl<>(List.of(o), pageable, 1);
        when(omnibusRepository.filtrarOmnibusSinFechas(
                eq("ABC"), eq(2), eq(5), eq(true), eq(pageable)))
                .thenReturn(pagina);

        Localidad destino = Localidad.builder()
                .id(7L).nombre("Montevideo").departamento(TipoDepartamento.MONTEVIDEO).build();
        MovimientoOmnibus mov = MovimientoOmnibus.builder()
                .destino(destino).build();
        lenient().when(movimientoOmnibusRepository
                .findFirstByOmnibusIdAndTipoInAndFechaFinBeforeOrderByFechaFinDesc(
                        eq(1L), eq(OmnibusService.TIPOS_VIAJE), any(LocalDateTime.class)))
                .thenReturn(Optional.of(mov));

        Page<OmnibusDto> resultado = service.buscarOmnibusPorFiltro(filtro, pageable);

        assertEquals(1, resultado.getTotalElements());
        OmnibusDto dto = resultado.getContent().get(0);
        assertEquals(1L, dto.getId());
        assertEquals("ABC123", dto.getMatricula());
        assertEquals(4, dto.getCapacidad());
        assertEquals("MONTEVIDEO - Montevideo", dto.getUbicacionActual());
        assertTrue(dto.isActivo());
        verify(omnibusRepository).filtrarOmnibusSinFechas("ABC", 2, 5, true, pageable);
        verify(movimientoOmnibusRepository)
                .findFirstByOmnibusIdAndTipoInAndFechaFinBeforeOrderByFechaFinDesc(eq(1L),
                        eq(OmnibusService.TIPOS_VIAJE), any(LocalDateTime.class));
    }

    @Test
    void testBuscarOmnibusPorFiltroConFechas() {
        LocalDateTime salida = LocalDateTime.of(2025, 6, 30, 10, 0);
        LocalDateTime llegada = LocalDateTime.of(2025, 6, 30, 18, 0);
        FiltroBusquedaOmnibusDto filtro = FiltroBusquedaOmnibusDto.builder()
                .matricula(null)
                .minAsientos(null)
                .maxAsientos(null)
                .activo(false)
                .localidadId(7L)
                .fechaHoraSalida(salida)
                .fechaHoraLlegada(llegada)
                .build();
        Pageable pageable = PageRequest.of(0, 5);
        Omnibus o = Omnibus.builder()
                .id(2L)
                .matricula("XYZ789")
                .cantidadAsientos(10)
                .activo(false)
                .build();
        Page<Omnibus> pagina = new PageImpl<>(List.of(o), pageable, 1);
        when(omnibusRepository.filtrarOmnibusConFechas(
                eq(""), eq(0), eq(Integer.MAX_VALUE), eq(false),
                eq(7L), eq(salida), eq(llegada),
                eq(OmnibusService.TIPOS_VIAJE), eq(pageable)))
                .thenReturn(pagina);

        Localidad destino = Localidad.builder()
                .id(7L).nombre("Montevideo").departamento(TipoDepartamento.MONTEVIDEO).build();
        MovimientoOmnibus mov = MovimientoOmnibus.builder()
                .destino(destino).build();
        when(movimientoOmnibusRepository
                .findFirstByOmnibusIdAndTipoInAndFechaFinBeforeOrderByFechaFinDesc(
                        eq(2L), eq(OmnibusService.TIPOS_VIAJE), eq(salida)))
                .thenReturn(Optional.of(mov));

        Page<OmnibusDto> resultado = service.buscarOmnibusPorFiltro(filtro, pageable);

        assertEquals(1, resultado.getTotalElements());
        OmnibusDto dto = resultado.getContent().get(0);
        assertEquals(2L, dto.getId());
        assertEquals("XYZ789", dto.getMatricula());
        assertEquals(10, dto.getCapacidad());
        assertEquals(destino.getNombreDepartamento(), dto.getUbicacionActual());
        assertFalse(dto.isActivo());
        verify(omnibusRepository).filtrarOmnibusConFechas(
                "", 0, Integer.MAX_VALUE, false,
                7L, salida, llegada,
                OmnibusService.TIPOS_VIAJE, pageable);
        verify(movimientoOmnibusRepository)
                .findFirstByOmnibusIdAndTipoInAndFechaFinBeforeOrderByFechaFinDesc(2L,
                        OmnibusService.TIPOS_VIAJE, salida);
    }


    @Test
    void testCambiarEstadoOmnibusNoExiste() {
        when(omnibusRepository.findById(5L)).thenReturn(Optional.empty());

        EntityNotFoundException ex = assertThrows(
                EntityNotFoundException.class,
                () -> service.cambiarEstado(5L, false)
        );
        assertEquals("Ómnibus no encontrado: 5", ex.getMessage());
    }

    @Test
    void testCambiarEstadoSinCambioSiMismoEstado() {
        Omnibus o = Omnibus.builder()
                .id(7L)
                .matricula("AAA111")
                .cantidadAsientos(20)
                .activo(true)
                .build();
        when(omnibusRepository.findById(7L)).thenReturn(Optional.of(o));

        OmnibusDto dto = service.cambiarEstado(7L, true);

        verify(omnibusRepository, never()).save(any());
        assertTrue(dto.isActivo());
        assertEquals(7L, dto.getId());
        assertEquals("AAA111", dto.getMatricula());
    }

    @Test
    void testCambiarEstadoDesactivarConMovimientosFuturos() {
        Omnibus o = Omnibus.builder()
                .id(9L)
                .matricula("BBB222")
                .cantidadAsientos(30)
                .activo(true)
                .build();
        when(omnibusRepository.findById(9L)).thenReturn(Optional.of(o));
        when(movimientoOmnibusRepository
                .existsByOmnibusIdAndFechaInicioAfter(eq(9L), any(LocalDateTime.class)))
                .thenReturn(true);

        OmnibusHasFutureMovementsException ex = assertThrows(
                OmnibusHasFutureMovementsException.class,
                () -> service.cambiarEstado(9L, false)
        );
        assertEquals(
                "No se puede desactivar el ómnibus 9 porque tiene movimientos programados en el futuro",
                ex.getMessage()
        );
    }

    @Test
    void testCambiarEstadoDesactivar() {
        Omnibus o = Omnibus.builder()
                .id(11L)
                .matricula("CCC333")
                .cantidadAsientos(25)
                .activo(true)
                .build();
        when(omnibusRepository.findById(11L)).thenReturn(Optional.of(o));
        when(movimientoOmnibusRepository
                .existsByOmnibusIdAndFechaInicioAfter(eq(11L), any(LocalDateTime.class)))
                .thenReturn(false);
        when(omnibusRepository.save(any(Omnibus.class))).thenAnswer(inv -> inv.getArgument(0));

        OmnibusDto dto = service.cambiarEstado(11L, false);
        verify(omnibusRepository).save(argThat(saved -> !saved.isActivo()));
        assertFalse(dto.isActivo());
        assertEquals(11L, dto.getId());
    }

    @Test
    void testCambiarEstadoReactivar() {
        Omnibus o = Omnibus.builder()
                .id(13L)
                .matricula("DDD444")
                .cantidadAsientos(15)
                .activo(false)
                .build();
        when(omnibusRepository.findById(13L)).thenReturn(Optional.of(o));
        when(omnibusRepository.save(any(Omnibus.class))).thenAnswer(inv -> inv.getArgument(0));

        OmnibusDto dto = service.cambiarEstado(13L, true);
        verify(omnibusRepository).save(argThat(Omnibus::isActivo));
        assertTrue(dto.isActivo());
        assertEquals(13L, dto.getId());
    }

    @Test
    void testListarDisponiblesConUbicacion() {
        FiltroDisponibilidadViajeDto filtro = new FiltroDisponibilidadViajeDto();
        filtro.setOrigenId(10L);
        filtro.setFechaHoraSalida(LocalDateTime.of(2025,1,1,8,0));
        filtro.setFechaHoraLlegada(LocalDateTime.of(2025,1,1,12,0));
        filtro.setMinAsientos(5);

        Pageable pageable = PageRequest.of(0, 10);

        Omnibus o = Omnibus.builder()
                .id(20L)
                .matricula("XYZ123")
                .cantidadAsientos(50)
                .build();
        Page<Omnibus> page = new PageImpl<>(List.of(o), pageable, 1);
        when(omnibusRepository.findDisponibles(
                eq(10L),
                eq(filtro.getFechaHoraSalida()),
                eq(filtro.getFechaHoraLlegada()),
                anyList(),
                eq(5),
                eq(pageable)
        )).thenReturn(page);

        Localidad dest = Localidad.builder()
                .id(99L)
                .nombre("Montevideo")
                .departamento(TipoDepartamento.MONTEVIDEO)
                .build();
        MovimientoOmnibus mov = MovimientoOmnibus.builder()
                .destino(dest)
                .tipo(TipoMovimientoOmnibus.VIAJE)
                .build();
        when(movimientoOmnibusRepository
                .findFirstByOmnibusIdAndTipoInAndFechaFinBeforeOrderByFechaFinDesc(
                        eq(20L),
                        anyList(),
                        eq(filtro.getFechaHoraSalida())
                ))
                .thenReturn(Optional.of(mov));

        Page<OmnibusDisponibleDto> resultado = service.listarDisponibles(filtro, pageable);

        assertEquals(1, resultado.getTotalElements());
        OmnibusDisponibleDto dto = resultado.getContent().get(0);
        assertEquals(20L, dto.getId());
        assertEquals("XYZ123", dto.getMatricula());
        assertEquals(50, dto.getCapacidad());
        assertEquals(dest.getNombreDepartamento(), dto.getUbicacionActual());
    }

    @Test
    void testListarDisponiblesSinUbicacion() {
        FiltroDisponibilidadViajeDto filtro = new FiltroDisponibilidadViajeDto();
        filtro.setOrigenId(11L);
        filtro.setFechaHoraSalida(LocalDateTime.of(2025,2,1,9,0));
        filtro.setFechaHoraLlegada(LocalDateTime.of(2025,2,1,13,0));
        filtro.setMinAsientos(2);

        Pageable pageable = PageRequest.of(0, 5);

        Omnibus o = Omnibus.builder()
                .id(21L)
                .matricula("ABC789")
                .cantidadAsientos(40)
                .build();
        Page<Omnibus> page = new PageImpl<>(List.of(o), pageable, 1);
        when(omnibusRepository.findDisponibles(
                eq(11L),
                eq(filtro.getFechaHoraSalida()),
                eq(filtro.getFechaHoraLlegada()),
                anyList(),
                eq(2),
                eq(pageable)
        )).thenReturn(page);

        when(movimientoOmnibusRepository
                .findFirstByOmnibusIdAndTipoInAndFechaFinBeforeOrderByFechaFinDesc(
                        eq(21L),
                        anyList(),
                        eq(filtro.getFechaHoraSalida())
                ))
                .thenReturn(Optional.empty());

        Page<OmnibusDisponibleDto> resultado = service.listarDisponibles(filtro, pageable);

        assertEquals(1, resultado.getTotalElements());
        OmnibusDisponibleDto dto = resultado.getContent().get(0);
        assertEquals(21L, dto.getId());
        assertEquals("ABC789", dto.getMatricula());
        assertEquals(40, dto.getCapacidad());
        assertEquals("Desconocido", dto.getUbicacionActual());
    }

    @Test
    void testImportarExito() throws CsvValidationException, IOException {
        String csv = "matricula,cantidadAsientos,localidadId\n"
                + "W4,15,4\n";
        MultipartFile file = new MockMultipartFile("f","omnibus.csv","text/csv",csv.getBytes(StandardCharsets.UTF_8));

        when(validator.validate(any(OmnibusCsvRepresentation.class)))
                .thenReturn(Collections.emptySet());
        when(localidadRepository.existsById(4L)).thenReturn(true);
        when(omnibusRepository.existsByMatricula("W4")).thenReturn(false);

        doReturn(null).when(service).crearOmnibus(any());

        BulkResponseDto resp = service.importarOmnibus(file);

        assertEquals(1, resp.getResults().size());
        BulkLineResult linea1 = resp.getResults().get(0);
        assertTrue(linea1.isCreado());
        assertEquals("OK", linea1.getMensaje());
    }


    @Test
    void testImportarCabecerasFaltantes() throws IOException, CsvValidationException {
        String csv = "matricula,cantidadAsientos\n" + "A1,10\n";
        MultipartFile file = new MockMultipartFile("f","omnibus.csv","text/csv",csv.getBytes(StandardCharsets.UTF_8));

        BulkResponseDto resp = service.importarOmnibus(file);

        assertEquals(1, resp.getResults().size());
        BulkLineResult linea0 = resp.getResults().get(0);
        assertFalse(linea0.isCreado());
        assertTrue(linea0.getMensaje().contains("encabezados obligatorios"));
    }

    @Test
    void testImportarDuplicadoEnArchivo() throws IOException, CsvValidationException {
        String csv = "matricula,cantidadAsientos,localidadId\n"
                + "X1,5,1\n"
                + "x1,6,1\n";
        MultipartFile file = new MockMultipartFile("f","omnibus.csv","text/csv",csv.getBytes(StandardCharsets.UTF_8));

        when(validator.validate(any(OmnibusCsvRepresentation.class)))
                .thenReturn(Collections.emptySet());
        when(localidadRepository.existsById(1L)).thenReturn(true);

        BulkResponseDto resp = service.importarOmnibus(file);

        assertEquals(2, resp.getResults().size());
        BulkLineResult linea1 = resp.getResults().get(1);
        assertFalse(linea1.isCreado());
        assertTrue(linea1.getMensaje().contains("duplicada en el archivo"));
    }

    @Test
    void testImportarYaExistente() throws IOException, CsvValidationException {
        String csv = "matricula,cantidadAsientos,localidadId\n"
                + "Y2,8,2\n";
        MultipartFile file = new MockMultipartFile("f","omnibus.csv","text/csv",csv.getBytes(StandardCharsets.UTF_8));

        when(validator.validate(any(OmnibusCsvRepresentation.class)))
                .thenReturn(Collections.emptySet());
        when(omnibusRepository.existsByMatricula("Y2")).thenReturn(true);

        BulkResponseDto resp = service.importarOmnibus(file);

        assertEquals(1, resp.getResults().size());
        BulkLineResult linea1 = resp.getResults().get(0);
        assertFalse(linea1.isCreado());
        assertTrue(linea1.getMensaje().contains("ya registrado"));
    }

    @Test
    void testImportarLocalidadNoEncontrada() throws IOException, CsvValidationException {
        String csv = "matricula,cantidadAsientos,localidadId\n"
                + "Z3,12,3\n";
        MultipartFile file = new MockMultipartFile("f","omnibus.csv","text/csv",csv.getBytes(StandardCharsets.UTF_8));

        when(validator.validate(any(OmnibusCsvRepresentation.class)))
                .thenReturn(Collections.emptySet());
        when(localidadRepository.existsById(3L)).thenReturn(false);

        BulkResponseDto resp = service.importarOmnibus(file);

        assertEquals(1, resp.getResults().size());
        BulkLineResult linea1 = resp.getResults().get(0);
        assertFalse(linea1.isCreado());
        assertTrue(linea1.getMensaje().contains("Localidad inicial no encontrada"));
    }

    @Test
    void testImportarConErroresDeValidacion() throws Exception {
        String csv = "matricula,cantidadAsientos,localidadId\n"
                + ",15,4\n"; 

        MultipartFile file = new MockMultipartFile(
                "f", "omnibus.csv", "text/csv",
                csv.getBytes(StandardCharsets.UTF_8)
        );

        @SuppressWarnings("unchecked")
        ConstraintViolation<OmnibusCsvRepresentation> vio =
                mock(ConstraintViolation.class);
        when(vio.getPropertyPath()).thenReturn(PathImpl.createPathFromString("matricula"));
        when(vio.getMessage()).thenReturn("no debe estar vacío");

        when(validator.validate(any(OmnibusCsvRepresentation.class)))
                .thenReturn(Collections.singleton(vio));

        BulkResponseDto resp = service.importarOmnibus(file);

        assertEquals(1, resp.getResults().size());
        BulkLineResult resultado = resp.getResults().get(0);
        assertFalse(resultado.isCreado());
        assertEquals("matricula: no debe estar vacío", resultado.getMensaje());
        verify(service, never()).crearOmnibus(any());
    }

    @Test
    void testImportarErrorDeTipo() throws Exception {
        String csv =
                "matricula,cantidadAsientos,localidadId\n" +
                        "W4,no_num,1";
        MultipartFile file = new MockMultipartFile(
                "f", "omnibus.csv", "text/csv",
                csv.getBytes(StandardCharsets.UTF_8)
        );

        BulkResponseDto resp = service.importarOmnibus(file);

        assertEquals(1, resp.getResults().size());
        BulkLineResult resultado = resp.getResults().get(0);

        assertFalse(resultado.isCreado(), "La línea no debe marcarse como creada");
        String msg = resultado.getMensaje();
        assertTrue(
                msg.startsWith("Error de tipo ':"),
                () -> "Se esperaba mensaje de tipo, fue: " + msg
        );
        assertEquals(2, resultado.getFila());
        verify(service, never()).crearOmnibus(any());
    }
}
