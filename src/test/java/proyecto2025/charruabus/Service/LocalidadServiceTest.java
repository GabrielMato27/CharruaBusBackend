package proyecto2025.charruabus.Service;

import com.opencsv.exceptions.CsvValidationException;
import jakarta.persistence.EntityNotFoundException;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import org.hibernate.validator.internal.engine.path.PathImpl;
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
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;
import proyecto2025.charruabus.Dto.Bulk.BulkLineResult;
import proyecto2025.charruabus.Dto.Bulk.BulkResponseDto;
import proyecto2025.charruabus.Dto.Localidad.AltaLocalidadDto;
import proyecto2025.charruabus.Dto.Localidad.FiltroBusquedaLocalidadDto;
import proyecto2025.charruabus.Dto.Localidad.LocalidadDto;
import proyecto2025.charruabus.Dto.Localidad.LocalidadNombreDepartamentoDto;
import proyecto2025.charruabus.Exception.LocalidadAlreadyExistsException;
import proyecto2025.charruabus.Helper.LocalidadCsvRepresentation;
import proyecto2025.charruabus.Model.Localidad;
import proyecto2025.charruabus.Model.Parada;
import proyecto2025.charruabus.Model.Viaje;
import proyecto2025.charruabus.Repository.LocalidadRepository;
import proyecto2025.charruabus.Repository.ParadaRepository;
import proyecto2025.charruabus.Type.TipoDepartamento;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class LocalidadServiceTest {

    @Mock
    private LocalidadRepository repository;
    @Mock
    private ParadaRepository paradaRepository;
    @Mock
    private Validator validator;
    @InjectMocks
    private LocalidadService service;

    private AltaLocalidadDto altaDto;

    @BeforeEach
    void setUp() {
        altaDto = new AltaLocalidadDto("Loc", TipoDepartamento.SORIANO);
        lenient().when(validator.validate(any(LocalidadCsvRepresentation.class)))
                .thenReturn(Collections.emptySet());
    }

    @Test
    void testAltaLocalidadExito() {
        when(repository.existsByNombreAndDepartamento("Loc", TipoDepartamento.SORIANO)).thenReturn(false);
        Localidad guardada = Localidad.builder().id(10L).nombre("Loc").departamento(TipoDepartamento.SORIANO).build();
        when(repository.save(any())).thenReturn(guardada);
        LocalidadDto dto = service.altaLocalidad(altaDto);
        assertThat(dto.getId()).isEqualTo(10L);
        assertThat(dto.getNombre()).isEqualTo("Loc");
    }

    @Test
    void testAltaLocalidadDuplicadaLanzaExcepcion() {
        when(repository.existsByNombreAndDepartamento("Loc", TipoDepartamento.SORIANO)).thenReturn(true);
        assertThatThrownBy(() -> service.altaLocalidad(altaDto))
                .isInstanceOf(LocalidadAlreadyExistsException.class)
                .hasMessageContaining("Ya existe una localidad 'Loc'");
    }

    @Test
    void testListarPaginado() {
        FiltroBusquedaLocalidadDto filtro = new FiltroBusquedaLocalidadDto("xy", List.of(TipoDepartamento.ARTIGAS));
        Pageable pg = PageRequest.of(0,2);
        Page<Localidad> pageEnt = new PageImpl<>(List.of(
                new Localidad(1L,"A",TipoDepartamento.ARTIGAS),
                new Localidad(2L,"B",TipoDepartamento.ARTIGAS)
        ), pg, 2);
        when(repository.filtrarLocalidad("xy", List.of(TipoDepartamento.ARTIGAS), pg)).thenReturn(pageEnt);
        Page<LocalidadDto> resultado = service.listarPaginado(filtro, pg);
        assertThat(resultado).hasSize(2)
                .extracting(LocalidadDto::getId).containsExactly(1L,2L);
    }

    @Test
    void testListarTodasOrdenadas() {
        Localidad l1 = new Localidad(1L,"X",TipoDepartamento.CANELONES);
        Localidad l2 = new Localidad(2L,"A",TipoDepartamento.SORIANO);
        when(repository.findAll()).thenReturn(List.of(l1,l2));
        List<LocalidadNombreDepartamentoDto> lista = service.listarTodas();
        assertThat(lista).extracting(LocalidadNombreDepartamentoDto::getNombreConDepartamento)
                .isSorted();
    }

    @Test
    void testFindByIdExito() {
        when(repository.findById(5L)).thenReturn(Optional.of(new Localidad(5L,"Z",TipoDepartamento.SORIANO)));
        LocalidadDto dto = service.findById(5L);
        assertThat(dto.getId()).isEqualTo(5L);
    }

    @Test
    void testFindByIdNoEncontradaLanza() {
        when(repository.findById(9L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.findById(9L))
                .isInstanceOf(EntityNotFoundException.class)
                .hasMessageContaining("Localidad no encontrada: 9");
    }

    @Test
    void testImportarLocalidadesCabeceraFaltante() throws IOException, CsvValidationException {
        String csv = "wrong,header\n";
        MultipartFile file = new MockMultipartFile("f","loc.csv","text/csv",csv.getBytes());
        BulkResponseDto resp = service.importarLocalidades(file);
        assertThat(resp.getResults()).hasSize(1);
        assertThat(resp.getResults().get(0).getFila()).isZero();
    }

    @Test
    void testImportarLocalidadesValido() throws Exception {
        String csv = "nombre,departamento\nLoc1,SORIANO\nLoc2,ARTIGAS\n";
        MultipartFile file = new MockMultipartFile("f","loc.csv","text/csv",csv.getBytes(StandardCharsets.UTF_8));
        when(repository.existsByNombreAndDepartamento("Loc1",TipoDepartamento.SORIANO)).thenReturn(false);
        when(repository.existsByNombreAndDepartamento("Loc2",TipoDepartamento.ARTIGAS)).thenReturn(false);
        BulkResponseDto resp = service.importarLocalidades(file);
        assertThat(resp.getResults()).allMatch(BulkLineResult::isCreado)
                .extracting(BulkLineResult::getFila).containsExactly(1,2);
        verify(repository).saveAll(anyList());
    }

    @Test
    void testImportarLocalidadesDuplicadaEnArchivo() throws Exception {
        String csv = "nombre,departamento\nX,SORIANO\nx,soriano\n";
        MultipartFile file = new MockMultipartFile("f","loc.csv","text/csv",csv.getBytes());
        BulkResponseDto resp = service.importarLocalidades(file);
        assertThat(resp.getResults()).anyMatch(r->!r.isCreado() && r.getMensaje().contains("duplicada en el archivo"));
    }

    @Test
    void testImportarLocalidadesConViolaciones() throws Exception {
        String csv = "nombre,departamento\n,ARTIGAS\n";
        MultipartFile file = new MockMultipartFile(
                "f", "loc.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8)
        );

        ConstraintViolation<LocalidadCsvRepresentation> vio = mock(ConstraintViolation.class);
        when(vio.getPropertyPath()).thenReturn(PathImpl.createPathFromString("nombre"));
        when(vio.getMessage()).thenReturn("El nombre es obligatorio");
        when(validator.validate(any(LocalidadCsvRepresentation.class)))
                .thenReturn(Set.of(vio));

        BulkResponseDto resp = service.importarLocalidades(file);

        assertThat(resp.getResults()).hasSize(1);
        BulkLineResult linea = resp.getResults().get(0);
        assertThat(linea.getFila()).isEqualTo(1);
        assertThat(linea.getMensaje()).contains("nombre: El nombre es obligatorio");
    }

    @Test
    void testImportarLocalidadesDepartamentoInvalido() throws Exception {
        String csv = "nombre,departamento\nX,INVALIDO\n";
        MultipartFile file = new MockMultipartFile(
                "f", "loc.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8)
        );

        when(validator.validate(any(LocalidadCsvRepresentation.class)))
                .thenReturn(Collections.emptySet());

        BulkResponseDto resp = service.importarLocalidades(file);

        assertThat(resp.getResults()).hasSize(1);
        BulkLineResult linea = resp.getResults().get(0);
        assertThat(linea.getFila()).isEqualTo(1);
        assertThat(linea.getMensaje()).isEqualTo("Departamento inválido: INVALIDO");
    }

    @Test
    void testImportarLocalidadesConErroresDeParseo() throws Exception {
        String csv =
                "nombre,departamento\n" +
                        "Loc1,SORIANO\n" +
                        "SoloNombre\n" +
                        "Loc2,ARTIGAS\n";
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "localidades.csv",
                "text/csv",
                csv.getBytes(StandardCharsets.UTF_8)
        );

        when(validator.validate(any(LocalidadCsvRepresentation.class)))
                .thenReturn(Collections.emptySet());
        when(repository.existsByNombreAndDepartamento("Loc1", TipoDepartamento.SORIANO)).thenReturn(false);
        when(repository.existsByNombreAndDepartamento("Loc2", TipoDepartamento.ARTIGAS)).thenReturn(false);

        BulkResponseDto resp = service.importarLocalidades(file);

        assertThat(resp.getResults())
                .hasSize(3)
                .extracting(BulkLineResult::getFila)
                .containsExactlyInAnyOrder(1, 2, 3);

        BulkLineResult err = resp.getResults().stream()
                .filter(r -> r.getFila() == 3)
                .findFirst().get();
        assertThat(err.isCreado()).isFalse();
        assertThat(err.getMensaje()).startsWith("Error de tipo");

        assertThat(resp.getResults().stream()
                .filter(BulkLineResult::isCreado)
                .map(BulkLineResult::getFila)
                .collect(Collectors.toList()))
                .containsExactlyInAnyOrder(1, 2);

        verify(repository).saveAll(argThat(iterable -> {
            List<String> nombres = new ArrayList<>();
            iterable.forEach(loc -> nombres.add(loc.getNombre()));
            return nombres.equals(List.of("Loc1", "Loc2"));
        }));
    }

    @Test
    void testImportarLocalidadesYaRegistradaEnSistema() throws Exception {
        String csv = "nombre,departamento\nX,SORIANO\n";
        MultipartFile file = new MockMultipartFile(
                "f", "loc.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8)
        );

        when(validator.validate(any(LocalidadCsvRepresentation.class)))
                .thenReturn(Collections.emptySet());
        when(repository.existsByNombreAndDepartamento("X", TipoDepartamento.SORIANO))
                .thenReturn(true);

        BulkResponseDto resp = service.importarLocalidades(file);

        assertThat(resp.getResults()).hasSize(1);
        BulkLineResult linea = resp.getResults().get(0);
        assertThat(linea.getFila()).isEqualTo(1);
        assertThat(linea.getMensaje())
                .contains("Localidad ya registrada en el sistema: X / SORIANO");
    }

    @Test
    void testObtenerLocalidadesOrigenValidasEliminaDuplicados() {
        Localidad loc = new Localidad(1L,"A",TipoDepartamento.FLORES);
        Localidad loc2 = new Localidad(2L,"B",TipoDepartamento.FLORES);
        Localidad loc3 = new Localidad(3L,"C",TipoDepartamento.FLORES);

        Viaje viaje = new Viaje();

        Viaje viaje2 = new Viaje();

        Parada p1 = new Parada(), p2 = new Parada(), p3 = new Parada(), p4 = new Parada();

        p1.setLocalidad(loc);
        p1.setViaje(viaje);

        p2.setLocalidad(loc2);
        p2.setViaje(viaje);

        p3.setLocalidad(loc2);
        p3.setViaje(viaje2);

        p4.setLocalidad(loc3);
        p4.setViaje(viaje2);

        viaje.setParadas(List.of(p1, p2));
        viaje2.setParadas(List.of(p3, p4));

        when(paradaRepository.findParadasDeViajesFuturos()).thenReturn(List.of(p1,p2,p3,p4));
        List<LocalidadNombreDepartamentoDto> lista = service.obtenerLocalidadesOrigenValidas();
        assertThat(lista).hasSize(2);
    }

    @Test
    void testObtenerDestinosPosiblesEliminaDuplicados() {
        Localidad loc = new Localidad(2L,"B",TipoDepartamento.TACUAREMBO);
        Parada p1 = new Parada(), p2 = new Parada();
        p1.setLocalidad(loc); p2.setLocalidad(loc);
        when(paradaRepository.findDestinosPosterioresPorOrigen(2L)).thenReturn(List.of(p1,p2));
        List<LocalidadNombreDepartamentoDto> lista = service.obtenerDestinosPosibles(2L);
        assertThat(lista).hasSize(1)
                .extracting(LocalidadNombreDepartamentoDto::getId).containsExactly(2L);
    }
}
