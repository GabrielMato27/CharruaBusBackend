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
import proyecto2025.charruabus.Dto.MovimientoOmnibus.AltaViajeExpresoDto;
import proyecto2025.charruabus.Dto.MovimientoOmnibus.MovimientoOmnibusDto;
import proyecto2025.charruabus.Filter.JwtTokenValidatorFilter;
import proyecto2025.charruabus.Service.MovimientoOmnibusService;
import proyecto2025.charruabus.Type.TipoMovimientoOmnibus;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = MovimientoOmnibusController.class, excludeFilters = {
        @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = JwtTokenValidatorFilter.class)
})
@AutoConfigureMockMvc(addFilters = false)
class MovimientoOmnibusControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private MovimientoOmnibusService movimientoOmnibusService;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void testRegistrarViajeExpresoDevuelve201() throws Exception {
        LocalDateTime inicio = LocalDateTime.now().plusDays(1).withHour(8).withMinute(0).withSecond(0).withNano(0);
        LocalDateTime fin = inicio.plusHours(4);

        AltaViajeExpresoDto requestDto = AltaViajeExpresoDto.builder()
                .omnibusId(1L)
                .destinoId(2L)
                .fechaHoraSalida(inicio)
                .fechaHoraLlegada(fin)
                .build();

        MovimientoOmnibusDto responseDto = MovimientoOmnibusDto.builder()
                .id(100L)
                .omnibusId(1L)
                .origenId(10L)
                .destinoId(2L)
                .fechaHoraSalida(requestDto.getFechaHoraSalida())
                .fechaHoraLlegada(requestDto.getFechaHoraLlegada())
                .tipoMovimientoOmnibus(TipoMovimientoOmnibus.EXPRESO)
                .viajeId(200L)
                .build();

        when(movimientoOmnibusService.registrarViajeExpreso(any())).thenReturn(responseDto);

        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

        mockMvc.perform(post("/movimiento-omnibus/expreso")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(requestDto)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.message").value("Viaje expreso registrado correctamente"))
                .andExpect(jsonPath("$.data.id").value(100))
                .andExpect(jsonPath("$.data.omnibusId").value(1))
                .andExpect(jsonPath("$.data.destinoId").value(2))
                .andExpect(jsonPath("$.data.tipoMovimientoOmnibus").value("EXPRESO"))
                .andExpect(jsonPath("$.data.viajeId").value(200))
                .andExpect(jsonPath("$.data.fechaHoraSalida").value(inicio.format(formatter)))
                .andExpect(jsonPath("$.data.fechaHoraLlegada").value(fin.format(formatter)));
    }
}
