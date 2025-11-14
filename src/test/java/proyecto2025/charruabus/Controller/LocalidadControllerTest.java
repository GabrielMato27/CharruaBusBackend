package proyecto2025.charruabus.Controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import proyecto2025.charruabus.Dto.Bulk.BulkLineResult;
import proyecto2025.charruabus.Dto.Bulk.BulkResponseDto;
import proyecto2025.charruabus.Dto.Localidad.AltaLocalidadDto;
import proyecto2025.charruabus.Dto.Localidad.LocalidadDto;
import proyecto2025.charruabus.Dto.Localidad.LocalidadNombreDepartamentoDto;
import proyecto2025.charruabus.Filter.JwtTokenValidatorFilter;
import proyecto2025.charruabus.Service.LocalidadService;
import proyecto2025.charruabus.Type.TipoDepartamento;

import java.util.ArrayList;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = LocalidadController.class, excludeFilters = {
        @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = JwtTokenValidatorFilter.class)
})
@AutoConfigureMockMvc(addFilters = false)
public class LocalidadControllerTest {
    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    LocalidadService localidadService;

    @Test
    void testAltaLocalidadDevuelve201() throws Exception {
        AltaLocalidadDto in  = new AltaLocalidadDto("Pando", TipoDepartamento.CANELONES);
        LocalidadDto created = new LocalidadDto(1L, "Pando", TipoDepartamento.CANELONES.name());
        when(localidadService.altaLocalidad(in)).thenReturn(created);

        mockMvc.perform(post("/localidades")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
          { "nombre":"Pando", "departamento":"CANELONES" }
        """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.message").value("Localidad creada con éxito"));
    }

    @Test
    void testAltaMasivaLocalidadesDevuelve200() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "localidades.csv", "text/csv", "nombre,departamento\nPando,CANELONES".getBytes()
        );

        BulkLineResult lineResult = new BulkLineResult(1, true, "OK");
        BulkResponseDto responseDto = new BulkResponseDto(new ArrayList<>(List.of(lineResult)));
        when(localidadService.importarLocalidades(any())).thenReturn(responseDto);

        mockMvc.perform(multipart("/localidades/bulk")
                        .file(file)
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Archivo procesado exitosamente."))
                .andExpect(jsonPath("$.data.results[0].fila").value(1))
                .andExpect(jsonPath("$.data.results[0].creado").value(true))
                .andExpect(jsonPath("$.data.results[0].mensaje").value("OK"));
    }

    @Test
    void testListarPaginadoDevuelve200() throws Exception {
        LocalidadDto dto = new LocalidadDto(1L, "Pando", "CANELONES");
        Page<LocalidadDto> page = new PageImpl<>(List.of(dto));

        when(localidadService.listarPaginado(any(), any())).thenReturn(page);

        mockMvc.perform(get("/localidades")
                        .param("page", "0")
                        .param("size", "10")
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].nombre").value("Pando"));
    }

    @Test
    void testListarTodasDevuelve200() throws Exception {
        LocalidadNombreDepartamentoDto dto = LocalidadNombreDepartamentoDto.builder()
                .id(1L)
                .nombreConDepartamento("Pando - CANELONES")
                .build();

        when(localidadService.listarTodas()).thenReturn(List.of(dto));

        mockMvc.perform(get("/localidades/all").with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(dto.getId()))
                .andExpect(jsonPath("$[0].nombreConDepartamento").value(dto.getNombreConDepartamento()));
    }

    @Test
    void testDetalleDevuelve200() throws Exception {
        LocalidadDto dto = new LocalidadDto(1L, "Pando", "CANELONES");

        when(localidadService.findById(1L)).thenReturn(dto);

        mockMvc.perform(get("/localidades/1").with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Localidad encontrada"))
                .andExpect(jsonPath("$.data.id").value(dto.getId()))
                .andExpect(jsonPath("$.data.nombre").value(dto.getNombre()))
                .andExpect(jsonPath("$.data.departamento").value(dto.getDepartamento()));
    }

    @Test
    void testGetLocalidadesOrigenValidasDevuelve200() throws Exception {
        LocalidadNombreDepartamentoDto dto = LocalidadNombreDepartamentoDto.builder()
                .id(1L)
                .nombreConDepartamento("Pando - CANELONES")
                .build();

        when(localidadService.obtenerLocalidadesOrigenValidas()).thenReturn(List.of(dto));

        mockMvc.perform(get("/localidades/origenes-posibles").with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].nombreConDepartamento").value(dto.getNombreConDepartamento()));
    }

    @Test
    void testGetDestinosPosiblesDevuelve200() throws Exception {
        LocalidadNombreDepartamentoDto dto = LocalidadNombreDepartamentoDto.builder()
                .id(2L)
                .nombreConDepartamento("Pando - CANELONES")
                .build();

        when(localidadService.obtenerDestinosPosibles(1L)).thenReturn(List.of(dto));

        mockMvc.perform(get("/localidades/destinos-posibles/1").with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].nombreConDepartamento").value(dto.getNombreConDepartamento()));
    }
}
