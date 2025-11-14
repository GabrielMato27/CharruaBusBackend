package proyecto2025.charruabus.Service;

import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.*;
import proyecto2025.charruabus.Dto.ConfiguracionSistema.AltaConfiguracionDto;
import proyecto2025.charruabus.Dto.ConfiguracionSistema.ConfiguracionSistemaDto;
import proyecto2025.charruabus.Model.ConfiguracionSistema;
import proyecto2025.charruabus.Repository.ConfiguracionSistemaRepository;

import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ConfiguracionSistemaServiceTest {

    @Mock
    private ConfiguracionSistemaRepository configuracionSistemaRepository;

    @InjectMocks
    private ConfiguracionSistemaService service;

    private ConfiguracionSistema entidad;
    private ConfiguracionSistemaDto dto;

    @BeforeEach
    void setUp() {
        entidad = ConfiguracionSistema.builder()
                .id(1L)
                .nombre("test")
                .valorInt(42)
                .valor("foo")
                .build();

        dto = ConfiguracionSistemaDto.builder()
                .id(entidad.getId())
                .nombre(entidad.getNombre())
                .valorInt(entidad.getValorInt())
                .valor(entidad.getValor())
                .build();
    }

    @Test
    void testBuscarTodasAplicaFiltroYMapeaADto() {
        Pageable pg = PageRequest.of(0, 10, Sort.unsorted());
        Page<ConfiguracionSistema> pageEnt = new PageImpl<>(List.of(entidad));
        when(configuracionSistemaRepository.findByNombreContainingIgnoreCase("te", pg)).thenReturn(pageEnt);
        try (MockedStatic<DtoService> ms = mockStatic(DtoService.class)) {
            ms.when(() -> DtoService.configuracionToDto(entidad)).thenReturn(dto);

            Page<ConfiguracionSistemaDto> result = service.findAll("te", pg);

            assertThat(result).hasSize(1)
                    .first().isEqualTo(dto);
        }
    }

    @Test
    void testBuscarPorIdExisteRetornaDto() {
        when(configuracionSistemaRepository.findById(1L)).thenReturn(Optional.of(entidad));
        try (MockedStatic<DtoService> ms = mockStatic(DtoService.class)) {
            ms.when(() -> DtoService.configuracionToDto(entidad)).thenReturn(dto);

            ConfiguracionSistemaDto result = service.findById(1L);

            assertThat(result).isEqualTo(dto);
        }
    }

    @Test
    void testBuscarPorIdNoEncontradoLanzaExcepcion() {
        when(configuracionSistemaRepository.findById(99L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.findById(99L))
                .isInstanceOf(EntityNotFoundException.class)
                .hasMessageContaining("No encontrada configuración con id 99");
    }

    @Test
    void testBuscarPorNombreExisteRetornaDto() {
        when(configuracionSistemaRepository.findByNombre("foo")).thenReturn(Optional.of(entidad));
        try (MockedStatic<DtoService> ms = mockStatic(DtoService.class)) {
            ms.when(() -> DtoService.configuracionToDto(entidad)).thenReturn(dto);

            ConfiguracionSistemaDto result = service.findByNombre("foo");

            assertThat(result).isEqualTo(dto);
        }
    }

    @Test
    void testBuscarPorNombreNoEncontradoLanzaExcepcion() {
        when(configuracionSistemaRepository.findByNombre("bar")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.findByNombre("bar"))
                .isInstanceOf(EntityNotFoundException.class)
                .hasMessageContaining("No encontrada configuración con nombre bar");
    }

    @Test
    void testAgregarConfiguracionNuevaGuardaYRetornaDto() {
        AltaConfiguracionDto alta = AltaConfiguracionDto.builder()
                .nombre("new")
                .valorInt(7)
                .valor("v")
                .build();

        when(configuracionSistemaRepository.findByNombre("new")).thenReturn(Optional.empty());
        ConfiguracionSistema saved = ConfiguracionSistema.builder()
                .id(2L).nombre("new").valorInt(7).valor("v").build();
        when(configuracionSistemaRepository.save(argThat(e ->
                e.getNombre().equals("new") &&
                        e.getValorInt().equals(7) &&
                        e.getValor().equals("v")
        ))).thenReturn(saved);

        try (MockedStatic<DtoService> ms = mockStatic(DtoService.class)) {
            ConfiguracionSistemaDto dto2 = ConfiguracionSistemaDto.builder()
                    .id(2L).nombre("new").valorInt(7).valor("v").build();
            ms.when(() -> DtoService.configuracionToDto(any(ConfiguracionSistema.class))).thenReturn(dto2);

            ConfiguracionSistemaDto result = service.addConfiguracion(alta);

            assertThat(result).isEqualTo(dto2);
        }
    }

    @Test
    void testAgregarConfiguracionNombreDuplicadoLanzaExcepcion() {
        AltaConfiguracionDto alta = AltaConfiguracionDto.builder()
                .nombre("dup").build();
        when(configuracionSistemaRepository.findByNombre("dup")).thenReturn(Optional.of(entidad));

        assertThatThrownBy(() -> service.addConfiguracion(alta))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Ya existe una configuración con nombre: dup");
    }

    @Test
    void testEditarConfiguracionActualizaYRetornaDto() {
        ConfiguracionSistemaDto edit = ConfiguracionSistemaDto.builder()
                .id(1L).nombre("upd").valorInt(8).valor("vv").build();

        when(configuracionSistemaRepository.findById(1L)).thenReturn(Optional.of(entidad));
        when(configuracionSistemaRepository.findByNombre("upd")).thenReturn(Optional.of(entidad));
        ConfiguracionSistema updatedEnt = ConfiguracionSistema.builder()
                .id(1L).nombre("upd").valorInt(8).valor("vv").build();
        when(configuracionSistemaRepository.save(entidad)).thenReturn(updatedEnt);

        try (MockedStatic<DtoService> ms = mockStatic(DtoService.class)) {
            ConfiguracionSistemaDto dtoUpd = ConfiguracionSistemaDto.builder()
                    .id(1L).nombre("upd").valorInt(8).valor("vv").build();
            ms.when(() -> DtoService.configuracionToDto(updatedEnt)).thenReturn(dtoUpd);

            ConfiguracionSistemaDto result = service.editConfiguracion(edit);

            assertThat(result).isEqualTo(dtoUpd);
        }
    }

    @Test
    void testEditarConfiguracionNoEncontradaLanzaExcepcion() {
        ConfiguracionSistemaDto edit = ConfiguracionSistemaDto.builder()
                .id(99L).nombre("x").build();
        when(configuracionSistemaRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.editConfiguracion(edit))
                .isInstanceOf(EntityNotFoundException.class)
                .hasMessageContaining("No existe configuración con id: 99");
    }

    @Test
    void testEditarConfiguracionConflictoNombreLanzaExcepcion() {
        ConfiguracionSistemaDto edit = ConfiguracionSistemaDto.builder()
                .id(1L).nombre("conf").build();
        ConfiguracionSistema other = ConfiguracionSistema.builder()
                .id(2L).nombre("conf").build();

        when(configuracionSistemaRepository.findById(1L)).thenReturn(Optional.of(entidad));
        when(configuracionSistemaRepository.findByNombre("conf")).thenReturn(Optional.of(other));

        assertThatThrownBy(() -> service.editConfiguracion(edit))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Ya existe otra configuración con nombre: conf");
    }

    @Test
    void testEliminarConfiguracionInvocaEliminacion() {
        when(configuracionSistemaRepository.findById(1L)).thenReturn(Optional.of(entidad));
        service.deleteConfiguracion(1L);
        verify(configuracionSistemaRepository).delete(entidad);
    }

    @Test
    void testEliminarConfiguracionNoEncontradaLanzaExcepcion() {
        when(configuracionSistemaRepository.findById(5L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.deleteConfiguracion(5L))
                .isInstanceOf(EntityNotFoundException.class)
                .hasMessageContaining("No existe configuración con id: 5");
    }

    @Test
    void testObtenerValorConfiguracionConValorRetornaValor() {
        entidad.setValor("foo");
        when(configuracionSistemaRepository.findByNombre("x")).thenReturn(Optional.of(entidad));

        String result = service.getValorConfiguracion("x", "def");
        assertThat(result).isEqualTo("foo");
    }

    @Test
    void testObtenerValorConfiguracionConValorNullRetornaPorDefecto() {
        entidad.setValor(null);
        when(configuracionSistemaRepository.findByNombre("x")).thenReturn(Optional.of(entidad));

        String result = service.getValorConfiguracion("x", "def");
        assertThat(result).isEqualTo("def");
    }

    @Test
    void testObtenerValorConfiguracionNoEncontradaRetornaPorDefecto() {
        when(configuracionSistemaRepository.findByNombre("x")).thenReturn(Optional.empty());

        String result = service.getValorConfiguracion("x", "def");
        assertThat(result).isEqualTo("def");
    }

    @Test
    void testObtenerValorConfiguracionIntConValorRetornaValor() {
        entidad.setValorInt(99);
        when(configuracionSistemaRepository.findByNombre("x")).thenReturn(Optional.of(entidad));

        int result = service.getValorConfiguracionInt("x", 7);
        assertThat(result).isEqualTo(99);
    }

    @Test
    void testObtenerValorConfiguracionIntConValorNullRetornaPorDefecto() {
        entidad.setValorInt(null);
        when(configuracionSistemaRepository.findByNombre("x")).thenReturn(Optional.of(entidad));

        int result = service.getValorConfiguracionInt("x", 7);
        assertThat(result).isEqualTo(7);
    }

    @Test
    void testObtenerValorConfiguracionIntNoEncontradaRetornaPorDefecto() {
        when(configuracionSistemaRepository.findByNombre("x")).thenReturn(Optional.empty());

        int result = service.getValorConfiguracionInt("x", 7);
        assertThat(result).isEqualTo(7);
    }
}

