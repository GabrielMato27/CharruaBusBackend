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
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import proyecto2025.charruabus.Dto.Pasaje.FiltroBusquedaPasajeDto;
import proyecto2025.charruabus.Dto.Pasaje.PasajeDto;
import proyecto2025.charruabus.Filter.JwtTokenValidatorFilter;
import proyecto2025.charruabus.Service.PasajeService;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = PasajeController.class, excludeFilters = {
        @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = JwtTokenValidatorFilter.class)
})
@AutoConfigureMockMvc(addFilters = false)
class PasajeControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private PasajeService pasajeService;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    @WithMockUser(username = "cliente@test.com", roles = "CLIENTE")
    void testDescargarTicketPdfPasajeDevuelve200() throws Exception {
        Long pasajeId = 42L;
        byte[] pdfBytes = new byte[] {0x25, 0x50}; // %P… bytes de ejemplo

        when(pasajeService.generarPasajePdf(eq(pasajeId), eq("cliente@test.com")))
                .thenReturn(pdfBytes);

        mockMvc.perform(get("/pasajes/{id}/pdf", pasajeId))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_PDF_VALUE))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=pasaje-" + pasajeId + ".pdf"))
                .andExpect(content().bytes(pdfBytes));
    }

    @Test
    @WithMockUser(username = "cliente@test.com", roles = "CLIENTE")
    void testBuscarHistorialClientePasajesDevuelve200() throws Exception {
        PasajeDto dto = new PasajeDto();
        dto.setId(7L);
        Page<PasajeDto> page = new PageImpl<>(List.of(dto));

        when(pasajeService.obtenerHistorialPasajes(
                eq(5L),
                eq("cliente@test.com"),
                any(FiltroBusquedaPasajeDto.class),
                any(Pageable.class)))
                .thenReturn(page);

        mockMvc.perform(get("/pasajes/cliente/{clienteId}", 5L)
                        .param("page", "0")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.content[0].id").value(7));
    }

    @Test
    @WithMockUser(roles = "VENDEDOR")
    void testReembolsarPasajeDevuelve200() throws Exception {
        Long pasajeId = 99L;
        doNothing().when(pasajeService).reembolsarPasaje(eq(pasajeId));

        mockMvc.perform(post("/pasajes/{pasajeId}/reembolsar", pasajeId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Pasaje reembolsado exitosamente"))
                .andExpect(jsonPath("$.data").isEmpty());
    }

    @Test
    @WithMockUser(username = "cliente@test.com", roles = {"CLIENTE", "VENDEDOR"})
    void testObtenerDetallePasajeDevuelve200() throws Exception {
        Long pasajeId = 55L;
        PasajeDto dto = new PasajeDto();
        dto.setId(pasajeId);
        when(pasajeService.obtenerDetallePasaje(eq(pasajeId), eq("cliente@test.com")))
                .thenReturn(dto);

        mockMvc.perform(get("/pasajes/{id}", pasajeId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Pasaje correctamente consultado"))
                .andExpect(jsonPath("$.data.id").value(pasajeId));
    }
}
