package proyecto2025.charruabus.Controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import proyecto2025.charruabus.Dto.ConfiguracionSistema.AltaConfiguracionDto;
import proyecto2025.charruabus.Dto.ConfiguracionSistema.ConfiguracionSistemaDto;
import proyecto2025.charruabus.Filter.JwtTokenValidatorFilter;
import proyecto2025.charruabus.Service.ConfiguracionSistemaService;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = ConfiguracionSistemaController.class, excludeFilters = {
        @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = JwtTokenValidatorFilter.class)
})
@AutoConfigureMockMvc(addFilters = false)
class ConfiguracionSistemaControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ConfiguracionSistemaService configuracionSistemaService;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void testListarConfiguracionesDevuelve200() throws Exception {
        ConfiguracionSistemaDto dto = new ConfiguracionSistemaDto(1L, "VENTA_HABILITADA", 1, null);
        Page<ConfiguracionSistemaDto> page = new PageImpl<>(List.of(dto));

        when(configuracionSistemaService.findAll(any(), any())).thenReturn(page);

        mockMvc.perform(get("/configuraciones")
                        .param("nombre", "VENTA_HABILITADA")
                        .param("page", "0")
                        .param("size", "10")
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].nombre").value("VENTA_HABILITADA"));
    }

    @Test
    void testDetallePorIdDevuelve200() throws Exception {
        ConfiguracionSistemaDto dto = new ConfiguracionSistemaDto(1L, "VENTA_HABILITADA", 1, null);
        when(configuracionSistemaService.findById(1L)).thenReturn(dto);

        mockMvc.perform(get("/configuraciones/1").with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Configuración encontrada"))
                .andExpect(jsonPath("$.data.nombre").value("VENTA_HABILITADA"));
    }

    @Test
    void testDetallePorNombreDevuelve200() throws Exception {
        ConfiguracionSistemaDto dto = new ConfiguracionSistemaDto(1L, "VENTA_HABILITADA", 1, null);
        when(configuracionSistemaService.findByNombre("VENTA_HABILITADA")).thenReturn(dto);

        mockMvc.perform(get("/configuraciones/nombre/VENTA_HABILITADA").with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Configuración encontrada"))
                .andExpect(jsonPath("$.data.valorInt").value(1));
    }

    @Test
    void testCrearConfiguracionDevuelve201() throws Exception {
        AltaConfiguracionDto requestDto = AltaConfiguracionDto.builder()
                .nombre("VENTA_HABILITADA")
                .valorInt(1)
                .build();

        ConfiguracionSistemaDto responseDto = ConfiguracionSistemaDto.builder()
                .id(10L)
                .nombre("VENTA_HABILITADA")
                .valorInt(1)
                .build();

        when(configuracionSistemaService.addConfiguracion(any())).thenReturn(responseDto);

        mockMvc.perform(post("/configuraciones")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(requestDto)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.message").value("Configuración creada con éxito"))
                .andExpect(jsonPath("$.data.nombre").value("VENTA_HABILITADA"));
    }

    @Test
    void testActualizarConfiguracionDevuelve200() throws Exception {
        ConfiguracionSistemaDto dto = ConfiguracionSistemaDto.builder()
                .id(10L)
                .nombre("VENTA_HABILITADA")
                .valor("true")
                .build();

        when(configuracionSistemaService.editConfiguracion(any())).thenReturn(dto);

        mockMvc.perform(put("/configuraciones/10")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Configuración actualizada con éxito"))
                .andExpect(jsonPath("$.data.valor").value("true"));
    }

    @Test
    void testEliminarConfiguracionDevuelve200() throws Exception {
        doNothing().when(configuracionSistemaService).deleteConfiguracion(10L);

        mockMvc.perform(delete("/configuraciones/10").with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Configuración eliminada con éxito"));
    }
}
