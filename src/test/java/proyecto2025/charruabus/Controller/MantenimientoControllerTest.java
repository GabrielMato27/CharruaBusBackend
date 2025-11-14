package proyecto2025.charruabus.Controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import proyecto2025.charruabus.Dto.Mantenimiento.AsignarMantenimientoDto;
import proyecto2025.charruabus.Dto.Mantenimiento.MantenimientoDto;
import proyecto2025.charruabus.Filter.JwtTokenValidatorFilter;
import proyecto2025.charruabus.Service.MantenimientoService;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = MantenimientoController.class, excludeFilters = {
        @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = JwtTokenValidatorFilter.class)
})
@AutoConfigureMockMvc(addFilters = false)
class MantenimientoControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private MantenimientoService mantenimientoService;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void testAsignarMantenimientoDevuelve201() throws Exception {
        LocalDateTime inicio = LocalDateTime.now().plusDays(1).withHour(8).withMinute(0).withSecond(0).withNano(0);
        LocalDateTime fin = inicio.plusHours(4);

        AsignarMantenimientoDto dto = new AsignarMantenimientoDto(
                1L,
                "Chequeo general",
                inicio,
                fin
        );

        MantenimientoDto responseDto = new MantenimientoDto(
                1L,
                dto.getMotivo(),
                dto.getFechaInicio(),
                dto.getFechaFin()
        );

        when(mantenimientoService.asignarMantenimiento(any())).thenReturn(responseDto);

        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

        mockMvc.perform(post("/mantenimientos")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.message").value("Mantenimiento creado con éxito"))
                .andExpect(jsonPath("$.data.idOmnibus").value(1))
                .andExpect(jsonPath("$.data.motivo").value(dto.getMotivo()))
                .andExpect(jsonPath("$.data.fechaInicio").value(dto.getFechaInicio().format(formatter)))
                .andExpect(jsonPath("$.data.fechaFin").value(dto.getFechaFin().format(formatter)));
    }
}
