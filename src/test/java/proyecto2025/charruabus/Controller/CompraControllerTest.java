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
import proyecto2025.charruabus.Dto.Compra.*;
import proyecto2025.charruabus.Filter.JwtTokenValidatorFilter;
import proyecto2025.charruabus.Service.CompraService;
import proyecto2025.charruabus.Service.JwtService;
import proyecto2025.charruabus.Type.TipoCancelacionCompra;
import proyecto2025.charruabus.Type.TipoDispositivo;
import proyecto2025.charruabus.Type.TipoEstadoCompra;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = CompraController.class, excludeFilters = {
        @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = JwtTokenValidatorFilter.class)
})
@AutoConfigureMockMvc(addFilters = false)
class CompraControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CompraService compraService;

    @MockitoBean
    private JwtService jwtService;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void testIniciarCompraDevuelve201() throws Exception {
        CompraRequestDto request = new CompraRequestDto();
        request.setViajeIdaId(1L);
        request.setClienteId(5L);
        request.setLocalidadOrigenId(10L);
        request.setLocalidadDestinoId(20L);
        request.setAsientosIda(new ArrayList<>(List.of(1,2,3,4)));

        CompraResponseDto response = new CompraResponseDto();

        when(jwtService.extractDevice(any())).thenReturn("WEB");
        when(compraService.iniciarCompra(any(), any(), eq(TipoDispositivo.WEB))).thenReturn(response);

        mockMvc.perform(post("/compras")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer faketoken")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.message").value("Compra iniciada"));
    }

    @Test
    void testIniciarCompraFallaPorListaDeAsientosVacia() throws Exception {
        CompraRequestDto request = new CompraRequestDto();
        request.setViajeIdaId(1L);
        request.setClienteId(5L);
        request.setLocalidadOrigenId(10L);
        request.setLocalidadDestinoId(20L);
        request.setAsientosIda(Collections.emptyList());

        mockMvc.perform(post("/compras")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer faketoken")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void testIniciarCompraFallaPorLocalidadesIguales() throws Exception {
        CompraRequestDto request = new CompraRequestDto();
        request.setViajeIdaId(1L);
        request.setClienteId(5L);
        request.setLocalidadOrigenId(10L);
        request.setLocalidadDestinoId(10L);
        request.setAsientosIda(List.of(1));

        mockMvc.perform(post("/compras")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer faketoken")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void testIniciarCompraFallaPorAsientosIdaYVueltaDesiguales() throws Exception {
        CompraRequestDto request = new CompraRequestDto();
        request.setViajeIdaId(1L);
        request.setViajeVueltaId(2L);
        request.setClienteId(5L);
        request.setLocalidadOrigenId(10L);
        request.setLocalidadDestinoId(20L);
        request.setParadaOrigenVueltaId(20L);
        request.setParadaDestinoVueltaId(10L);
        request.setAsientosIda(List.of(1, 2));
        request.setAsientosVuelta(List.of(3)); // Diferente tamaño

        mockMvc.perform(post("/compras")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer faketoken")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void testIniciarCompraFallaPorParadasDeVueltaIncorrectas() throws Exception {
        CompraRequestDto request = new CompraRequestDto();
        request.setViajeIdaId(1L);
        request.setViajeVueltaId(2L);
        request.setClienteId(5L);
        request.setLocalidadOrigenId(10L);
        request.setLocalidadDestinoId(20L);
        request.setParadaOrigenVueltaId(30L);
        request.setParadaDestinoVueltaId(40L);
        request.setAsientosIda(List.of(1, 2));
        request.setAsientosVuelta(List.of(3, 4));

        mockMvc.perform(post("/compras")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer faketoken")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void testIniciarCompraFallaPorAsientosDuplicados() throws Exception {
        CompraRequestDto request = new CompraRequestDto();
        request.setViajeIdaId(1L);
        request.setClienteId(5L);
        request.setLocalidadOrigenId(10L);
        request.setLocalidadDestinoId(20L);
        request.setAsientosIda(List.of(1, 1));

        mockMvc.perform(post("/compras")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer faketoken")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(username="cliente@test.com", roles="CLIENTE")
    void testBuscarHistorialClienteDevuelve200() throws Exception {
        CompraDto dto = new CompraDto();
        dto.setId(1L);
        Page<CompraDto> page = new PageImpl<>(List.of(dto));

        when(compraService.obtenerHistorialCompras(eq(5L), eq("cliente@test.com"), any(), any()))
                .thenReturn(page);

        mockMvc.perform(get("/compras/cliente/5")
                        .with(csrf())
                        .param("page", "0")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.content[0].id").value(1));
    }

    @Test
    @WithMockUser(username = "vendedor@test.com", roles = "VENDEDOR")
    void testBuscarConFiltroDevuelve200() throws Exception {
        CompraDto dto = new CompraDto();
        dto.setId(42L);

        Page<CompraDto> page = new PageImpl<>(List.of(dto));
        when(compraService.obtenerCompras(any(FiltroBusquedaCompraDto.class), any(Pageable.class)))
                .thenReturn(page);

        mockMvc.perform(get("/compras")
                        .with(csrf())
                        .param("page", "0")
                        .param("size", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.content[0].id").value(42));
    }

    @Test
    @WithMockUser(username = "cliente@test.com", roles = "CLIENTE")
    void testDetalleCompraDevuelve200() throws Exception {
        DetalleCompraDto detalle = new DetalleCompraDto();
        detalle.setId(99L);
        detalle.setEstado(TipoEstadoCompra.COMPLETADA);

        when(compraService.obtenerDetalleCompra(eq(99L), eq("cliente@test.com")))
                .thenReturn(detalle);

        mockMvc.perform(get("/compras/99")
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Compra correctamente consultada"))
                .andExpect(jsonPath("$.data.id").value(99))
                .andExpect(jsonPath("$.data.estado").value("COMPLETADA"));
    }

    @Test
    @WithMockUser(username = "cliente@test.com", roles = "CLIENTE")
    void testDescargarTicketPdfDevuelve200YPdf() throws Exception {
        Long compraId = 42L;
        byte[] pdfMock = "PDF-DUMMY".getBytes();

        when(compraService.generarPdfCompra(eq(compraId), eq("cliente@test.com")))
                .thenReturn(pdfMock);

        mockMvc.perform(get("/compras/{id}/pdf", compraId)
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_PDF_VALUE))
                .andExpect(header().string(
                        HttpHeaders.CONTENT_DISPOSITION,
                        "inline; filename=compra-" + compraId + ".pdf"
                ))
                .andExpect(content().bytes(pdfMock));
    }

    @Test
    @WithMockUser(username = "cliente@test.com", roles = {"CLIENTE"})
    void testConfirmarCompraDevuelve200() throws Exception {
        ConfirmCompraRequestDto request = new ConfirmCompraRequestDto();
        request.setSessionId("sess_123");

        CompraResponseDto responseDto = new CompraResponseDto();
        when(compraService.confirmarCompra(eq("sess_123"))).thenReturn(responseDto);

        mockMvc.perform(post("/compras/confirmar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Compra confirmada exitosamente"))
                .andExpect(jsonPath("$.data").exists());
    }

    @Test
    @WithMockUser(username = "vendedor@test.com", roles = {"VENDEDOR"})
    void testCancelarCompraDevuelve200() throws Exception {
        CancelarCompraRequestDto request = new CancelarCompraRequestDto();
        request.setSessionId("sess_456");

        CompraResponseDto responseDto = new CompraResponseDto();
        when(compraService.cancelarCompra(eq("sess_456"), eq(TipoCancelacionCompra.MANUAL)))
                .thenReturn(responseDto);

        mockMvc.perform(post("/compras/cancelar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Compra cancelada exitosamente"))
                .andExpect(jsonPath("$.data").exists());
    }

    @Test
    @WithMockUser(username = "vendedor@test.com", roles = {"VENDEDOR"})
    void testReembolsarCompraDevuelve200() throws Exception {
        Long compraId = 99L;

        doNothing().when(compraService).reembolsarCompra(eq(compraId));

        mockMvc.perform(post("/compras/{compraId}/reembolsar", compraId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Compra reembolsada exitosamente"))
                .andExpect(jsonPath("$.data").isEmpty());
    }
}
