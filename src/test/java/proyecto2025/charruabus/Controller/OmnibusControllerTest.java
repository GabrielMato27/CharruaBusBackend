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
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import proyecto2025.charruabus.Dto.Bulk.BulkLineResult;
import proyecto2025.charruabus.Dto.Bulk.BulkResponseDto;
import proyecto2025.charruabus.Dto.MovimientoOmnibus.MovimientoOmnibusDto;
import proyecto2025.charruabus.Dto.Omnibus.AltaOmnibusDto;
import proyecto2025.charruabus.Dto.Omnibus.OmnibusConAsientosDto;
import proyecto2025.charruabus.Dto.Omnibus.OmnibusDisponibleDto;
import proyecto2025.charruabus.Dto.Omnibus.OmnibusDto;
import proyecto2025.charruabus.Filter.JwtTokenValidatorFilter;
import proyecto2025.charruabus.Service.MovimientoOmnibusService;
import proyecto2025.charruabus.Service.OmnibusService;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = OmnibusController.class, excludeFilters = {
        @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = JwtTokenValidatorFilter.class)
})
@AutoConfigureMockMvc(addFilters = false)
class OmnibusControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private OmnibusService omnibusService;

    @MockitoBean
    private MovimientoOmnibusService movimientoOmnibusService;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void testCrearOmnibusDevuelve201() throws Exception {
        AltaOmnibusDto dto = new AltaOmnibusDto("SBA1234", 45, 1L);
        OmnibusDto responseDto = new OmnibusDto(1L, "SBA1234", 45, "Montevideo", true);

        when(omnibusService.crearOmnibus(any())).thenReturn(responseDto);

        mockMvc.perform(post("/omnibus")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.message").value("Omnibus creado con éxito"))
                .andExpect(jsonPath("$.data.matricula").value("SBA1234"));
    }

    @Test
    void testAltaMasivaOmnibusDevuelve200() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "omnibus.csv", "text/csv", "matricula,cantidadAsientos,localidadOrigen\nSBA1234,45,1".getBytes());
        BulkResponseDto responseDto = new BulkResponseDto(List.of(new BulkLineResult(1, true, "OK")));

        when(omnibusService.importarOmnibus(any())).thenReturn(responseDto);

        mockMvc.perform(multipart("/omnibus/bulk").file(file).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Archivo procesado exitosamente."))
                .andExpect(jsonPath("$.data.results[0].creado").value(true));
    }

    @Test
    void testBuscarOmnibusPorFiltroDevuelve200() throws Exception {
        OmnibusDto dto = new OmnibusDto(1L, "SBA1234", 45, "Montevideo", true);
        Page<OmnibusDto> page = new PageImpl<>(List.of(dto));

        when(omnibusService.buscarOmnibusPorFiltro(any(), any())).thenReturn(page);

        mockMvc.perform(get("/omnibus")
                        .param("page", "0")
                        .param("size", "10")
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].matricula").value("SBA1234"));
    }

    @Test
    void testCambiarEstadoDevuelve200() throws Exception {
        OmnibusDto dto = new OmnibusDto(1L, "SBA1234", 45, "Montevideo", false);

        when(omnibusService.cambiarEstado(1L, false)).thenReturn(dto);

        mockMvc.perform(patch("/omnibus/1/estado")
                        .param("activo", "false")
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Omnibus actualizado exitosamente."))
                .andExpect(jsonPath("$.data.activo").value(false));
    }

    @Test
    void testListarMovimientosOmnibusDevuelve200() throws Exception {
        MovimientoOmnibusDto mov = MovimientoOmnibusDto.builder()
                .id(1L)
                .omnibusId(1L)
                .origenId(10L)
                .destinoId(11L)
                .build();

        Page<MovimientoOmnibusDto> page = new PageImpl<>(List.of(mov));
        when(movimientoOmnibusService.findViajesPorFiltro(eq(1L), any(), any())).thenReturn(page);

        mockMvc.perform(get("/omnibus/1/movimientos")
                        .param("page", "0")
                        .param("size", "10")
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].omnibusId").value(1));
    }

    @Test
    void testListarDisponiblesDevuelve200() throws Exception {
        OmnibusDisponibleDto dto = new OmnibusDisponibleDto(1L, "SBA1234", 45, "Montevideo");
        Page<OmnibusDisponibleDto> page = new PageImpl<>(List.of(dto));

        when(omnibusService.listarDisponibles(any(), any())).thenReturn(page);

        LocalDateTime salida = LocalDateTime.now().plusDays(1).withHour(8).withMinute(0).withSecond(0).withNano(0);
        LocalDateTime llegada = salida.plusHours(4);

        mockMvc.perform(get("/omnibus/disponibles")
                        .param("origenId", "1")
                        .param("destinoId", "2")
                        .param("fechaHoraSalida", salida.toString())
                        .param("fechaHoraLlegada", llegada.toString())
                        .param("minAsientos", "1")
                        .param("page", "0")
                        .param("size", "10")
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].matricula").value("SBA1234"));
    }

    @Test
    void testGetOmnibusConAsientosDevuelve200() throws Exception {
        OmnibusConAsientosDto dto = new OmnibusConAsientosDto(1L, "SBA1234", 45, true, "Colonia", List.of());

        when(omnibusService.findByIdWithAsientos(1L)).thenReturn(dto);

        mockMvc.perform(get("/omnibus/1").with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Omnibus consultado exitosamente."))
                .andExpect(jsonPath("$.data.matricula").value("SBA1234"));
    }
}
