package proyecto2025.charruabus.Controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.data.domain.*;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import proyecto2025.charruabus.Dto.Estadisticas.*;
import proyecto2025.charruabus.Filter.JwtTokenValidatorFilter;
import proyecto2025.charruabus.Service.*;
import proyecto2025.charruabus.Type.TipoDepartamento;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = EstadisticaController.class, excludeFilters = {
        @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = JwtTokenValidatorFilter.class)
})
@AutoConfigureMockMvc(addFilters = false)
class EstadisticaControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private PasajeService pasajeService;

    @MockitoBean
    private UsuarioService usuarioService;

    @MockitoBean
    private MovimientoOmnibusService movimientoOmnibusService;

    @MockitoBean
    private CompraService compraService;

    @MockitoBean
    private TokenService tokenService;

    @MockitoBean
    private PdfService pdfService;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    @WithMockUser(roles = "VENDEDOR")
    void testGetViajesPorDepartamento() throws Exception {
        EstadisticaViajePorDepartamentoDto dto =
                new EstadisticaViajePorDepartamentoDto("CANELONES", 42);
        Page<EstadisticaViajePorDepartamentoDto> page =
                new PageImpl<>(List.of(dto), PageRequest.of(0, 10), 1);

        when(movimientoOmnibusService.obtenerViajesPorDepartamentoPageable(
                ArgumentMatchers.any(), ArgumentMatchers.any(),
                ArgumentMatchers.any(), ArgumentMatchers.any(),
                ArgumentMatchers.anyString(), ArgumentMatchers.anyBoolean(),
                ArgumentMatchers.any(Pageable.class)))
                .thenReturn(page);

        mockMvc.perform(get("/viajes/departamento")
                        .param("page", "0")
                        .param("size", "10")
                        .param("ordenarPor", "departamento")
                        .param("ascendente", "true")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].departamento").value("CANELONES"))
                .andExpect(jsonPath("$.content[0].cantidadViajes").value(42))
                .andExpect(jsonPath("$.page.totalElements").value(1));
    }

    @Test
    @WithMockUser(roles = "VENDEDOR")
    void testExportCsvViajesPorDepartamento() throws Exception {
        EstadisticaViajePorDepartamentoDto dto1 =
                new EstadisticaViajePorDepartamentoDto("MONTEVIDEO", 10);
        EstadisticaViajePorDepartamentoDto dto2 =
                new EstadisticaViajePorDepartamentoDto("SALTO", 5);
        when(movimientoOmnibusService.obtenerViajesPorDepartamentoOrdenado(
                ArgumentMatchers.any(), ArgumentMatchers.any(),
                ArgumentMatchers.any(), ArgumentMatchers.any(),
                ArgumentMatchers.anyString(), ArgumentMatchers.anyBoolean()))
                .thenReturn(List.of(dto1, dto2));

        mockMvc.perform(get("/viajes/departamento/export/csv")
                        .param("ordenarPor", "departamento")
                        .param("ascendente", "true"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", "attachment; filename=viajes_departamento.csv"))
                .andExpect(content().contentType("text/csv"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Departamento,Cantidad de viajes")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("MONTEVIDEO,10")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("SALTO,5")));
    }

    @Test
    @WithMockUser(roles = "VENDEDOR")
    void testExportPdfViajesPorDepartamento() throws Exception {
        EstadisticaViajePorDepartamentoDto dto1 =
                new EstadisticaViajePorDepartamentoDto("MONTEVIDEO", 10);
        EstadisticaViajePorDepartamentoDto dto2 =
                new EstadisticaViajePorDepartamentoDto("SALTO", 5);

        List<EstadisticaViajePorDepartamentoDto> datos = List.of(dto1, dto2);

        when(movimientoOmnibusService.obtenerViajesPorDepartamentoOrdenado(
                ArgumentMatchers.any(), ArgumentMatchers.any(),
                ArgumentMatchers.any(), ArgumentMatchers.any(),
                ArgumentMatchers.anyString(), ArgumentMatchers.anyBoolean()))
                .thenReturn(datos);

        byte[] pdfBytes = new byte[]{0x25, 0x50, 0x44, 0x46};

        when(pdfService.generarPdfEstadisticaViajes(datos)).thenReturn(pdfBytes);

        mockMvc.perform(get("/viajes/departamento/export/pdf")
                        .param("ordenarPor", "departamento")
                        .param("ascendente", "true"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", "inline; filename=estadisticas_viajes.pdf"))
                .andExpect(content().contentType(MediaType.APPLICATION_PDF));
    }

    @Test
    void testGetViajesPorOmnibus() throws Exception {
        EstadisticaOmnibusDto dto1 = new EstadisticaOmnibusDto("ABC-123", 5);
        EstadisticaOmnibusDto dto2 = new EstadisticaOmnibusDto("XYZ-789", 8);
        List<EstadisticaOmnibusDto> contenido = List.of(dto1, dto2);

        Pageable pageable = PageRequest.of(1, 2, Sort.by("matricula").ascending());
        Page<EstadisticaOmnibusDto> paginaMock = new PageImpl<>(contenido, pageable, 10);

        when(movimientoOmnibusService
                .obtenerCantidadViajesPorOmnibusPageable(
                        eq(LocalDate.of(2024, 1, 1)),
                        eq(LocalDate.of(2024, 12, 31)),
                        eq("matricula"),
                        eq(true),
                        any(Pageable.class)
                )
        ).thenReturn(paginaMock);

        mockMvc.perform(get("/omnibus/viajes")
                        .param("fechaInicio", "2024-01-01")
                        .param("fechaFin",    "2024-12-31")
                        .param("page",        "1")
                        .param("size",        "2")
                        .param("ordenarPor",  "matricula")
                        .param("ascendente",  "true")
                )
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.page.number").value(1))
                .andExpect(jsonPath("$.page.size").value(2))
                .andExpect(jsonPath("$.page.totalElements").value(10))
                .andExpect(jsonPath("$.page.totalPages").value(5))
                .andExpect(jsonPath("$.content[0].matricula").value("ABC-123"))
                .andExpect(jsonPath("$.content[0].cantidad").value(5))
                .andExpect(jsonPath("$.content[1].matricula").value("XYZ-789"))
                .andExpect(jsonPath("$.content[1].cantidad").value(8));
    }

    @Test
    void testMantenimientosPorOmnibus() throws Exception {
        EstadisticaOmnibusDto dto1 = new EstadisticaOmnibusDto("BUS-101", 2);
        EstadisticaOmnibusDto dto2 = new EstadisticaOmnibusDto("BUS-202", 5);
        List<EstadisticaOmnibusDto> contenido = List.of(dto1, dto2);

        Pageable pageable = PageRequest.of(0, 10, Sort.by("cantidad").descending());
        Page<EstadisticaOmnibusDto> paginaMock = new PageImpl<>(contenido, pageable, 20);

        when(movimientoOmnibusService
                .obtenerCantidadMantenimientosPorOmnibusPageable(
                        eq(LocalDate.of(2024, 1, 1)),
                        eq(LocalDate.of(2024, 12, 31)),
                        eq("cantidad"),
                        eq(false),
                        any(Pageable.class)
                )
        ).thenReturn(paginaMock);

        mockMvc.perform(get("/omnibus/mantenimientos")
                        .param("fechaInicio", "2024-01-01")
                        .param("fechaFin", "2024-12-31")
                        .param("page", "0")
                        .param("size", "10")
                        .param("ordenarPor", "cantidad")
                        .param("ascendente", "false")
                )
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.page.number").value(0))
                .andExpect(jsonPath("$.page.size").value(10))
                .andExpect(jsonPath("$.page.totalElements").value(20))
                .andExpect(jsonPath("$.page.totalPages").value(2))
                .andExpect(jsonPath("$.content[0].matricula").value("BUS-101"))
                .andExpect(jsonPath("$.content[0].cantidad").value(2))
                .andExpect(jsonPath("$.content[1].matricula").value("BUS-202"))
                .andExpect(jsonPath("$.content[1].cantidad").value(5));
    }

    @Test
    void testExportPdfViajesOmnibus() throws Exception {
        List<EstadisticaOmnibusDto> datos = List.of(
                new EstadisticaOmnibusDto("BUS-1", 12),
                new EstadisticaOmnibusDto("BUS-2", 5)
        );
        byte[] pdfMock = new byte[]{0x25, 0x50, 0x44, 0x46};

        when(movimientoOmnibusService
                .obtenerCantidadViajesPorOmnibusOrdenado(
                        eq(LocalDate.of(2024, 1, 1)),
                        eq(LocalDate.of(2024, 12, 31)),
                        eq("cantidad"),
                        eq(false)
                )
        ).thenReturn(datos);

        when(pdfService.generarPdfEstadisticaOmnibusViajes(datos))
                .thenReturn(pdfMock);

        mockMvc.perform(get("/omnibus/viajes/export/pdf")
                        .param("fechaInicio", "2024-01-01")
                        .param("fechaFin",    "2024-12-31")
                        .param("ordenarPor",  "cantidad")
                        .param("ascendente",  "false")
                )
                .andExpect(status().isOk())
                .andExpect(content().contentType("application/pdf"))
                .andExpect(header().string("Content-Disposition",
                        "inline; filename=estadisticas_viajes_omnibus.pdf"))
                .andExpect(content().bytes(pdfMock));
    }

    @Test
    void testExportCsvViajesOmnibus() throws Exception {
        List<EstadisticaOmnibusDto> datos = List.of(
                new EstadisticaOmnibusDto("BUS-1", 12),
                new EstadisticaOmnibusDto("BUS-2", 5)
        );

        when(movimientoOmnibusService
                .obtenerCantidadViajesPorOmnibusOrdenado(
                        eq(LocalDate.of(2024, 1, 1)),
                        eq(LocalDate.of(2024, 12, 31)),
                        eq("cantidad"),
                        eq(false)
                )
        ).thenReturn(datos);

        mockMvc.perform(get("/omnibus/viajes/export/csv")
                        .param("fechaInicio", "2024-01-01")
                        .param("fechaFin",    "2024-12-31")
                        .param("ordenarPor",  "cantidad")
                        .param("ascendente",  "false")
                )
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/csv"))
                .andExpect(header().string("Content-Disposition",
                        "attachment; filename=viajes_omnibus.csv"))
                .andExpect(content().string(String.join(
                        System.lineSeparator(),
                        "Matrícula,Cantidad de viajes",
                        "BUS-1,12",
                        "BUS-2,5",
                        ""
                )));
    }

    @Test
    void testExportCsvMantenimientosOmnibus() throws Exception {
        List<EstadisticaOmnibusDto> datos = List.of(
                new EstadisticaOmnibusDto("BUS-100", 2),
                new EstadisticaOmnibusDto("BUS-200", 5)
        );

        when(movimientoOmnibusService
                .obtenerCantidadMantenimientosPorOmnibusOrdenado(
                        eq(LocalDate.of(2024,1,1)),
                        eq(LocalDate.of(2024,12,31)),
                        eq("matricula"),
                        eq(true)
                )
        ).thenReturn(datos);

        mockMvc.perform(get("/omnibus/mantenimientos/export/csv")
                        .param("fechaInicio", "2024-01-01")
                        .param("fechaFin",    "2024-12-31")
                        .param("ordenarPor",  "matricula")
                        .param("ascendente",  "true")
                )
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/csv"))
                .andExpect(header().string(
                        "Content-Disposition",
                        "attachment; filename=mantenimientos_omnibus.csv"
                ))
                .andExpect(content().string(String.join(
                        System.lineSeparator(),
                        "Matrícula,Cantidad de mantenimientos",
                        "BUS-100,2",
                        "BUS-200,5",
                        ""
                )));
    }


    @Test
    void testExportPdfMantenimientosOmnibus() throws Exception {
        List<EstadisticaOmnibusDto> datos = List.of(
                new EstadisticaOmnibusDto("BUS-1", 3),
                new EstadisticaOmnibusDto("BUS-2", 1)
        );
        byte[] fakePdf = new byte[]{0x25,0x50,0x44,0x46};
        when(movimientoOmnibusService
                .obtenerCantidadMantenimientosPorOmnibusOrdenado(
                        eq(LocalDate.of(2024,1,1)),
                        eq(LocalDate.of(2024,12,31)),
                        eq("cantidad"),
                        eq(false)
                )
        ).thenReturn(datos);

        when(pdfService.generarPdfEstadisticaOmnibusMantenimientos(datos))
                .thenReturn(fakePdf);

        mockMvc.perform(get("/omnibus/mantenimientos/export/pdf")
                        .param("fechaInicio", "2024-01-01")
                        .param("fechaFin",    "2024-12-31")
                        .param("ordenarPor",  "cantidad")
                        .param("ascendente",  "false")
                )
                .andExpect(status().isOk())
                .andExpect(content().contentType("application/pdf"))
                .andExpect(header().string(
                        "Content-Disposition",
                        "inline; filename=estadisticas_mantenimientos_omnibus.pdf"
                ))
                .andExpect(content().bytes(fakePdf));
    }

    @Test
    void testGetEstadisticaPasajes() throws Exception {
        EstadisticaPasajeDto dto = new EstadisticaPasajeDto();
        dto.setVendidos(100);
        dto.setDevueltos(10);
        dto.setTasaDevolucion(0.10);

        when(pasajeService.obtenerEstadisticaPasajes(
                eq(LocalDate.of(2024,1,1)),
                eq(LocalDate.of(2024,12,31)),
                eq(TipoDepartamento.MONTEVIDEO),
                eq(TipoDepartamento.CANELONES))
        ).thenReturn(dto);

        mockMvc.perform(get("/pasajes/estadisticas")
                        .param("fechaInicio", "2024-01-01")
                        .param("fechaFin",    "2024-12-31")
                        .param("origen",      "MONTEVIDEO")
                        .param("destino",     "CANELONES")
                )
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.vendidos").value(100))
                .andExpect(jsonPath("$.devueltos").value(10))
                .andExpect(jsonPath("$.tasaDevolucion").value(0.10));
    }

    @Test
    void testExportEstadisticaPasajesCsv() throws Exception {
        EstadisticaPasajeDto dto = new EstadisticaPasajeDto();
        dto.setDestino(TipoDepartamento.SORIANO.name());
        dto.setVendidos(200);
        dto.setDevueltos(50);
        dto.setTasaVenta(95.00);
        dto.setTasaDevolucion(25.00);

        when(pasajeService.obtenerEstadisticaPasajes(
                eq(LocalDate.of(2024,1,1)),
                eq(LocalDate.of(2024,12,31)),
                eq(TipoDepartamento.MONTEVIDEO),
                eq(TipoDepartamento.SORIANO))
        ).thenReturn(dto);

        mockMvc.perform(get("/pasajes/estadisticas/export/csv")
                        .param("fechaInicio", "2024-01-01")
                        .param("fechaFin",    "2024-12-31")
                        .param("origen",      "MONTEVIDEO")
                        .param("destino",     "SORIANO")
                )
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/csv"))
                .andExpect(header().string(
                        "Content-Disposition",
                        "attachment; filename=estadisticas_pasajes.csv"
                ))
                .andExpect(content().string(Matchers.containsString("Destino,Vendidos,Devueltos,TasaVenta,TasaDevolucion")))
                .andExpect(content().string(Matchers.containsString("SORIANO,200,50,95,00%,25,00%")));
    }

    @Test
    void testExportEstadisticaPasajesPdf() throws Exception {
        EstadisticaPasajeDto dto = new EstadisticaPasajeDto();
        dto.setDestino(TipoDepartamento.CANELONES.name());
        dto.setVendidos(120);
        dto.setDevueltos(30);
        dto.setTasaVenta(80.00);
        dto.setTasaDevolucion(20.00);

        when(pasajeService.obtenerEstadisticaPasajes(
                eq(null),
                eq(LocalDate.of(2024,12,31)),
                eq(null),
                eq(null))
        ).thenReturn(dto);

        byte[] pdfBytes = new byte[] { 0x25, 0x50, 0x44, 0x46 };
        when(pdfService.generarPdfEstadisticaPasajes(dto)).thenReturn(pdfBytes);

        mockMvc.perform(get("/pasajes/estadisticas/export/pdf")
                        .param("fechaFin", "2024-12-31")
                )
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andExpect(header().string(
                        "Content-Disposition",
                        "inline; filename=estadisticas_pasajes.pdf"
                ))
                .andExpect(content().bytes(pdfBytes));
    }

    @Test
    void testExportEstadisticasAgrupadasCsv() throws Exception {
        List<EstadisticaPasajeDto> datos = List.of(
                new EstadisticaPasajeDto(TipoDepartamento.CANELONES.name(), 150, 30, 80.0, 20.0),
                new EstadisticaPasajeDto(TipoDepartamento.MONTEVIDEO.name(), 200, 50, 80.0, 20.0)
        );

        when(pasajeService.obtenerAgrupadosPorDepartamentoOrdenado(
                eq(LocalDate.of(2024,1,1)),
                eq(LocalDate.of(2024,12,31)),
                eq(null),
                eq(null),
                eq("vendidos"),
                eq(false)
        )).thenReturn(datos);

        String esperado =
                "Departamento,Vendidos\n" +
                        "CANELONES,150\n" +
                        "MONTEVIDEO,200\n";

        mockMvc.perform(get("/pasajes/estadisticas/agrupado/export/csv")
                        .param("fechaInicio", "2024-01-01")
                        .param("fechaFin",    "2024-12-31")
                        .param("ordenarPor",  "vendidos")
                        .param("ascendente",  "false")
                )
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/csv"))
                .andExpect(header().string(
                        "Content-Disposition",
                        "attachment; filename=estadisticas_pasajes_agrupado.csv"
                ))
                .andExpect(result -> {
                    String actual = result.getResponse().getContentAsString()
                            .replaceAll("\\r\\n?", "\n");
                    assertEquals(esperado, actual);
                });
    }

    @Test
    void testExportEstadisticasAgrupadasPdf() throws Exception {
        var datos = List.of(
                new EstadisticaPasajeDto(TipoDepartamento.CANELONES.name(), 150, 30, 80.0, 20.0),
                new EstadisticaPasajeDto(TipoDepartamento.MONTEVIDEO.name(), 200, 50, 80.0, 20.0)
        );
        when(pasajeService.obtenerAgrupadosPorDepartamentoOrdenado(
                any(), any(), any(), any(), eq("vendidos"), eq(true)
        )).thenReturn(datos);

        byte[] pdfBytes = new byte[]{0x25,0x50,0x44,0x46};
        when(pdfService.generarPdfEstadisticaPasajesAgrupado(datos)).thenReturn(pdfBytes);

        mockMvc.perform(get("/pasajes/estadisticas/agrupado/export/pdf")
                                .param("ordenarPor", "vendidos")
                )
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andExpect(header().string(
                        "Content-Disposition",
                        "inline; filename=estadisticas_pasajes_agrupado.pdf"
                ))
                .andExpect(content().bytes(pdfBytes));
    }

    @Test
    void testGetEstadisticasAgrupadas() throws Exception {
        EstadisticaPasajeDto dto1 = new EstadisticaPasajeDto(
                TipoDepartamento.CANELONES.name(), 150, 30, 80.0, 20.0
        );
        EstadisticaPasajeDto dto2 = new EstadisticaPasajeDto(
                TipoDepartamento.MONTEVIDEO.name(), 200, 50, 80.0, 20.0
        );
        List<EstadisticaPasajeDto> lista = List.of(dto1, dto2);

        Page<EstadisticaPasajeDto> page = new PageImpl<>(
                lista,
                PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "vendidos")),
                lista.size()
        );

        when(pasajeService.obtenerAgrupadosPorDepartamentoPageable(
                any(), any(), any(), any(),
                eq("vendidos"), eq(false),
                eq(PageRequest.of(0, 10))
        )).thenReturn(page);

        mockMvc.perform(get("/pasajes/estadisticas/agrupado")
                        .param("ordenarPor", "vendidos")
                        .param("ascendente", "false")
                        .param("page", "0")
                        .param("size", "10")
                )
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.content[0].destino").value("CANELONES"))
                .andExpect(jsonPath("$.content[0].vendidos").value(150))
                .andExpect(jsonPath("$.content[1].destino").value("MONTEVIDEO"))
                .andExpect(jsonPath("$.content[1].vendidos").value(200))
                .andExpect(jsonPath("$.page.number").value(0))
                .andExpect(jsonPath("$.page.size").value(10))
                .andExpect(jsonPath("$.page.totalElements").value(2));
    }

    @Test
    void testGetUsuariosPorTipo() throws Exception {
        EstadisticaUsuarioDto dto1 = new EstadisticaUsuarioDto("ADMIN", 5L);
        EstadisticaUsuarioDto dto2 = new EstadisticaUsuarioDto("CLIENTE", 12L);
        Page<EstadisticaUsuarioDto> page = new PageImpl<>(
                Arrays.asList(dto1, dto2),
                PageRequest.of(0, 10),
                2
        );
        when(usuarioService
                .obtenerCantidadUsuariosPorTipoPageable(eq("tipo"), eq(true), any(Pageable.class)))
                .thenReturn(page);

        mockMvc.perform(get("/usuarios/estadisticas/tipo")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.content[0].tipo").value("ADMIN"))
                .andExpect(jsonPath("$.content[0].cantidad").value(5))
                .andExpect(jsonPath("$.content[1].tipo").value("CLIENTE"))
                .andExpect(jsonPath("$.content[1].cantidad").value(12))
                .andExpect(jsonPath("$.page.number").value(0))
                .andExpect(jsonPath("$.page.size").value(10));

        verify(usuarioService).obtenerCantidadUsuariosPorTipoPageable("tipo", true, PageRequest.of(0, 10));
    }

    @Test
    void testGetComprasClientes() throws Exception {
        EstadisticaClienteComprasDto dto1 =
                new EstadisticaClienteComprasDto("test1@gmail.com", 1L, new BigDecimal("500.00"));
        EstadisticaClienteComprasDto dto2 =
                new EstadisticaClienteComprasDto("test2@gmail.com",2L, new BigDecimal("300.00"));
        Page<EstadisticaClienteComprasDto> page = new PageImpl<>(
                Arrays.asList(dto1, dto2),
                PageRequest.of(0, 10),
                2
        );

        when(compraService
                .obtenerComprasClientesPageable(
                        isNull(), isNull(),
                        eq("totalGastado"), eq(false),
                        any(Pageable.class)))
                .thenReturn(page);

        mockMvc.perform(get("/usuarios/estadisticas/compras-clientes")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.content[0].email").value(dto1.getEmail()))
                .andExpect(jsonPath("$.content[0].cantidadPasajes").value(1))
                .andExpect(jsonPath("$.content[0].totalGastado").value(500.00))
                .andExpect(jsonPath("$.content[1].email").value(dto2.getEmail()))
                .andExpect(jsonPath("$.content[1].cantidadPasajes").value(2))
                .andExpect(jsonPath("$.content[1].totalGastado").value(300.00))
                .andExpect(jsonPath("$.page.number").value(0))
                .andExpect(jsonPath("$.page.size").value(10));

        verify(compraService)
                .obtenerComprasClientesPageable(
                        null, null,
                        "totalGastado", false,
                        PageRequest.of(0, 10));
    }

    @Test
    void testExportUsuariosPorTipoCsv() throws Exception {
        List<EstadisticaUsuarioDto> datos = Arrays.asList(
                new EstadisticaUsuarioDto("ADMIN", 5L),
                new EstadisticaUsuarioDto("CLIENTE", 12L)
        );
        when(usuarioService.obtenerCantidadUsuariosPorTipo()).thenReturn(datos);


        String esperado = "Tipo,Cantidad\nADMIN,5\nCLIENTE,12\n";

        mockMvc.perform(get("/usuarios/estadisticas/tipo/export/csv"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/csv"))
                .andExpect(header().string("Content-Disposition", "attachment; filename=usuarios_por_tipo.csv"))
                .andExpect(result -> {
                    String actual = result.getResponse().getContentAsString()
                            .replaceAll("\\r\\n?", "\n");
                    assertEquals(esperado, actual);
                });

        verify(usuarioService).obtenerCantidadUsuariosPorTipo();
    }

    @Test
    void testExportUsuariosPorTipoPdf() throws Exception {
        List<EstadisticaUsuarioDto> datos = Arrays.asList(
                new EstadisticaUsuarioDto("ADMIN", 5L),
                new EstadisticaUsuarioDto("CLIENTE", 12L)
        );
        byte[] pdfBytes = new byte[] {0x25,0x50,0x44,0x46};
        when(usuarioService.obtenerCantidadUsuariosPorTipo()).thenReturn(datos);
        when(pdfService.generarPdfEstadisticaUsuarios(datos)).thenReturn(pdfBytes);

        mockMvc.perform(get("/usuarios/estadisticas/tipo/export/pdf"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("application/pdf"))
                .andExpect(header().string("Content-Disposition", "inline; filename=usuarios_por_tipo.pdf"))
                .andExpect(content().bytes(pdfBytes));

        verify(usuarioService).obtenerCantidadUsuariosPorTipo();
        verify(pdfService).generarPdfEstadisticaUsuarios(datos);
    }

    @Test
    void testExportTopClientesCsv() throws Exception {
        List<EstadisticaClienteComprasDto> datos = Arrays.asList(
                new EstadisticaClienteComprasDto("usuario1@ejemplo.com", 3L, new BigDecimal("150.00")),
                new EstadisticaClienteComprasDto("usuario2@ejemplo.com", 1L, new BigDecimal("50.00"))
        );
        when(compraService.obtenerComprasClientes(null, null)).thenReturn(datos);

        String expectedCsv = ""
                + "Email,Cantidad de Pasajes,Total Gastado (UYU)\n"
                + "usuario1@ejemplo.com,3,150,00\n"
                + "usuario2@ejemplo.com,1,50,00\n";

        mockMvc.perform(get("/usuarios/estadisticas/compras-clientes/export/csv"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/csv"))
                .andExpect(header().string("Content-Disposition", "attachment; filename=compras_clientes.csv"))
                .andExpect(result -> {
                    String actual = result.getResponse().getContentAsString()
                            .replaceAll("\\r\\n?", "\n");
                    assertEquals(expectedCsv, actual);
                });

        verify(compraService).obtenerComprasClientes(null, null);
    }

    @Test
    void testExportTopClientesPdf_DefaultParameters() throws Exception {
        List<EstadisticaClienteComprasDto> datos = Arrays.asList(
                new EstadisticaClienteComprasDto("user1@ejemplo.com", 2L,  new BigDecimal("100.00")),
                new EstadisticaClienteComprasDto("user2@ejemplo.com", 4L,  new BigDecimal("400.00"))
        );
        byte[] pdfBytes = {0x25,0x50,0x44,0x46};
        when(compraService.obtenerComprasClientes(null, null)).thenReturn(datos);
        when(pdfService.generarPdfComprasClientes(datos)).thenReturn(pdfBytes);

        mockMvc.perform(get("/usuarios/estadisticas/compras-clientes/export/pdf"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("application/pdf"))
                .andExpect(header().string("Content-Disposition", "inline; filename=compras_clientes.pdf"))
                .andExpect(content().bytes(pdfBytes));

        verify(compraService).obtenerComprasClientes(null, null);
        verify(pdfService).generarPdfComprasClientes(datos);
    }

    @Test
    void testGetEstadisticaLogueos() throws Exception {
        EstadisticaLogueosDto dto1 = new EstadisticaLogueosDto("a@ejemplo.com", 2L);
        EstadisticaLogueosDto dto2 = new EstadisticaLogueosDto("b@ejemplo.com", 3L);
        Page<EstadisticaLogueosDto> page = new PageImpl<>(
                Arrays.asList(dto1, dto2),
                PageRequest.of(0, 10),
                2
        );
        when(tokenService.obtenerEstadisticaLogueosPageable(
                isNull(), isNull(), anyString(), anyBoolean(), any(Pageable.class)))
                .thenReturn(page);

        mockMvc.perform(get("/usuarios/estadisticas/logueos")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.content[0].email").value("a@ejemplo.com"))
                .andExpect(jsonPath("$.content[0].cantidadLogueos").value(2))
                .andExpect(jsonPath("$.page.number").value(0))
                .andExpect(jsonPath("$.page.size").value(10));

        verify(tokenService)
                .obtenerEstadisticaLogueosPageable(
                        isNull(),
                        isNull(),
                        anyString(),
                        anyBoolean(),
                        any(Pageable.class)
                );
    }

    @Test
    void testExportLogueosCsv() throws Exception {
        List<EstadisticaLogueosDto> datos = Arrays.asList(
                new EstadisticaLogueosDto("x@ejemplo.com", 4L),
                new EstadisticaLogueosDto("y@ejemplo.com", 6L)
        );
        when(tokenService.obtenerEstadisticaLogueos(null, null)).thenReturn(datos);

        String expectedCsv =
                "Email,Cantidad de logueos\n" +
                        "x@ejemplo.com,4\n" +
                        "y@ejemplo.com,6\n";

        mockMvc.perform(get("/usuarios/estadisticas/logueos/export/csv"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/csv"))
                .andExpect(header().string("Content-Disposition", "attachment; filename=usuarios_logueados.csv"))
                .andExpect(result -> {
                    String actual = result.getResponse().getContentAsString()
                            .replaceAll("\\r\\n?", "\n");
                    assertEquals(expectedCsv, actual);
                });

        verify(tokenService).obtenerEstadisticaLogueos(null, null);
    }

    @Test
    void testExportLogueosPdf() throws Exception {
        List<EstadisticaLogueosDto> datos = Arrays.asList(
                new EstadisticaLogueosDto("m@ejemplo.com", 1L)
        );
        byte[] pdfBytes = {0x25, 0x50, 0x44, 0x46};
        when(tokenService.obtenerEstadisticaLogueos(null, null)).thenReturn(datos);
        when(pdfService.generarPdfEstadisticaLogueos(datos)).thenReturn(pdfBytes);

        mockMvc.perform(get("/usuarios/estadisticas/logueos/export/pdf"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("application/pdf"))
                .andExpect(header().string("Content-Disposition", "inline; filename=usuarios_logueados.pdf"))
                .andExpect(content().bytes(pdfBytes));

        verify(tokenService).obtenerEstadisticaLogueos(null, null);
        verify(pdfService).generarPdfEstadisticaLogueos(datos);
    }
}
