package proyecto2025.charruabus.Service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedConstruction;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.io.ClassPathResource;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;
import proyecto2025.charruabus.Dto.Estadisticas.*;
import proyecto2025.charruabus.Model.Compra;
import proyecto2025.charruabus.Model.Pasaje;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PdfServiceTest {

    @Mock
    private TemplateEngine thymeleaf;

    @InjectMocks
    private PdfService pdfService;

    private final byte[] dummyImg = "pngdata".getBytes(StandardCharsets.UTF_8);
    private final String dummyB64 = Base64.getEncoder().encodeToString(dummyImg);

    private AutoCloseable stubLogoAndTemplate(String templateName) {
        MockedConstruction<ClassPathResource> resConstruction = mockConstruction(
                ClassPathResource.class,
                (mock, ctx) -> when(mock.getInputStream())
                        .thenReturn(new ByteArrayInputStream(dummyImg))
        );
        when(thymeleaf.process(eq(templateName), any(Context.class)))
                .thenAnswer(inv -> {
                    Context c = inv.getArgument(1, Context.class);
                    assertThat(c.getVariable("logoBase64")).isEqualTo(dummyB64);
                    return "<html><body>ok</body></html>";
                });
        return resConstruction;
    }

    @Test
    void testGenerarPdfEstadisticaLogueosDevuelvePdfValido() throws Exception {
        when(thymeleaf.process(eq("estadisticas-logueos-template"), any(Context.class)))
                .thenReturn("<html><body>hola</body></html>");

        byte[] pdf = pdfService.generarPdfEstadisticaLogueos(
                List.of(new EstadisticaLogueosDto("a@x.com", 2))
        );

        String header = new String(pdf, 0, 4, StandardCharsets.US_ASCII);
        assertThat(header).isEqualTo("%PDF");
        assertThat(pdf.length).isGreaterThan(100);
    }

    @Test
    void testGenerarPdfEstadisticaLogueosLanzaRuntimeExceptionEnError() {
        when(thymeleaf.process(eq("estadisticas-logueos-template"), any(Context.class)))
                .thenThrow(new RuntimeException("plantilla no encontrada"));

        Throwable thrown = catchThrowable(() ->
                pdfService.generarPdfEstadisticaLogueos(List.of())
        );

        assertThat(thrown)
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("Error generando PDF de estadísticas de logueos");

        Throwable cause = thrown.getCause();
        assertThat(cause)
                .isNotNull()
                .hasMessageContaining("plantilla no encontrada");
    }

    @Test
    void testGenerarPdfCompraDevuelvePdfValido() throws Exception {
        Compra compra = Compra.builder()
                .id(1L)
                .fechaCompra(LocalDateTime.now())
                .build();
        Map<Long, List<Pasaje>> itin = Map.of(1L, List.of());

        try (var ignored = stubLogoAndTemplate("ticket-template")) {
            byte[] pdf = pdfService.generarPdfCompra(compra, itin);
            String hdr = new String(pdf, 0, 4, StandardCharsets.US_ASCII);
            assertThat(hdr).isEqualTo("%PDF");
        }
    }

    @Test
    void testGenerarPdfPasajeDevuelvePdfValido() throws Exception {
        Compra compra = Compra.builder().id(2L).build();
        Pasaje pasaje = Pasaje.builder().id(5L).build();

        try (var ignored = stubLogoAndTemplate("ticket-detail-template")) {
            byte[] pdf = pdfService.generarPdfPasaje(compra, pasaje);
            String hdr = new String(pdf, 0, 4, StandardCharsets.US_ASCII);
            assertThat(hdr).isEqualTo("%PDF");
        }
    }

    @Test
    void testGenerarPdfEstadisticaViajesDevuelvePdfValido() {
        when(thymeleaf.process(eq("estadisticas-viajes-template"), any(Context.class)))
                .thenReturn("<html><body>viajes</body></html>");

        byte[] pdf = pdfService.generarPdfEstadisticaViajes(
                List.of(new EstadisticaViajePorDepartamentoDto("Dep", 12L))
        );
        String hdr = new String(pdf, 0, 4, StandardCharsets.US_ASCII);
        assertThat(hdr).isEqualTo("%PDF");
    }

    @Test
    void testGenerarPdfEstadisticaOmnibusViajesDevuelvePdfValido() {
        when(thymeleaf.process(eq("estadisticas-omnibus-viajes-template"), any(Context.class)))
                .thenReturn("<html><body>omnibus</body></html>");

        byte[] pdf = pdfService.generarPdfEstadisticaOmnibusViajes(
                List.of(new EstadisticaOmnibusDto("OMN", 3L))
        );
        String hdr = new String(pdf, 0, 4, StandardCharsets.US_ASCII);
        assertThat(hdr).isEqualTo("%PDF");
    }

    @Test
    void testGenerarPdfEstadisticaOmnibusMantenimientosDevuelvePdfValido() {
        when(thymeleaf.process(eq("estadisticas-omnibus-mantenimientos-template"), any(Context.class)))
                .thenReturn("<html><body>omnibus</body></html>");

        byte[] pdf = pdfService.generarPdfEstadisticaOmnibusMantenimientos(
                List.of(new EstadisticaOmnibusDto("OMN", 3L))
        );
        String hdr = new String(pdf, 0, 4, StandardCharsets.US_ASCII);
        assertThat(hdr).isEqualTo("%PDF");
    }

    @Test
    void testGenerarPdfEstadisticaPasajesDevuelvePdfValido() {
        when(thymeleaf.process(eq("estadisticas-pasajes-template"), any(Context.class)))
                .thenReturn("<html><body>pasajes</body></html>");

        EstadisticaPasajeDto dto = new EstadisticaPasajeDto(
                "DestX", 50L, 5L, 91.0, 9.0
        );
        byte[] pdf = pdfService.generarPdfEstadisticaPasajes(dto);
        String hdr = new String(pdf, 0, 4, StandardCharsets.US_ASCII);
        assertThat(hdr).isEqualTo("%PDF");
    }

    @Test
    void testGenerarPdfEstadisticaPasajesAgrupadoDevuelvePdfValido() {
        when(thymeleaf.process(eq("estadisticas-pasajes-agrupado-template"), any(Context.class)))
                .thenReturn("<html><body>agrupado</body></html>");

        List<EstadisticaPasajeDto> datos = List.of(
                new EstadisticaPasajeDto("A", 30L, 3L, 90.0, 10.0),
                new EstadisticaPasajeDto("B", 20L, 2L, 90.5, 9.5)
        );
        byte[] pdf = pdfService.generarPdfEstadisticaPasajesAgrupado(datos);
        String hdr = new String(pdf, 0, 4, StandardCharsets.US_ASCII);
        assertThat(hdr).isEqualTo("%PDF");
    }

    @Test
    void testGenerarPdfEstadisticaUsuariosDevuelvePdfValido() {
        when(thymeleaf.process(eq("estadisticas-usuarios-template"), any(Context.class)))
                .thenReturn("<html><body>usuarios</body></html>");

        byte[] pdf = pdfService.generarPdfEstadisticaUsuarios(
                List.of(new EstadisticaUsuarioDto("Tipo", 4L))
        );
        String hdr = new String(pdf, 0, 4, StandardCharsets.US_ASCII);
        assertThat(hdr).isEqualTo("%PDF");
    }

    @Test
    void testGenerarPdfComprasClientesDevuelvePdfValido() {
        when(thymeleaf.process(eq("estadisticas-compras-clientes-template"), any(Context.class)))
                .thenReturn("<html><body>compras</body></html>");

        byte[] pdf = pdfService.generarPdfComprasClientes(
                List.of(new EstadisticaClienteComprasDto("cli@example.com", 7L, java.math.BigDecimal.valueOf(123.45)))
        );
        String hdr = new String(pdf, 0, 4, StandardCharsets.US_ASCII);
        assertThat(hdr).isEqualTo("%PDF");
    }

    @Test
    void testGenerarPdfCompraLanzaRuntimeExceptionEnError() {
        Compra compra = Compra.builder().id(7L).build();
        Map<Long, List<Pasaje>> itin = Map.of();

        try (var ignored = mockConstruction(ClassPathResource.class, (mock, ctx) -> {
            when(mock.getInputStream()).thenThrow(new IOException("no image"));
        })) {
            RuntimeException ex = assertThrows(
                    RuntimeException.class,
                    () -> pdfService.generarPdfCompra(compra, itin)
            );
            assertThat(ex).hasMessageContaining("Error generando PDF para compra 7");
            assertThat(ex.getCause()).isInstanceOf(IOException.class)
                    .hasMessageContaining("no image");
        }
    }

    @Test
    void testGenerarPdfPasajeLanzaRuntimeExceptionEnError() throws Exception {
        Compra compra = Compra.builder().id(8L).build();
        Pasaje pasaje = Pasaje.builder().id(9L).build();

        try (var res = mockConstruction(ClassPathResource.class, (mock, ctx) ->
                when(mock.getInputStream()).thenReturn(new ByteArrayInputStream(dummyImg))
        )) {
            when(thymeleaf.process(eq("ticket-detail-template"), any(Context.class)))
                    .thenThrow(new RuntimeException("tpl missing"));

            RuntimeException ex = assertThrows(
                    RuntimeException.class,
                    () -> pdfService.generarPdfPasaje(compra, pasaje)
            );
            assertThat(ex.getMessage()).contains("Error generando PDF para pasaje 8");
            assertThat(ex.getCause())
                    .isInstanceOf(RuntimeException.class)
                    .hasMessageContaining("tpl missing");
        }
    }

    @Test
    void testGenerarPdfEstadisticaViajesLanzaRuntimeExceptionEnError() {
        when(thymeleaf.process(eq("estadisticas-viajes-template"), any(Context.class)))
                .thenThrow(new RuntimeException("tpl fallida"));

        RuntimeException ex = assertThrows(
                RuntimeException.class,
                () -> pdfService.generarPdfEstadisticaViajes(List.of(new EstadisticaViajePorDepartamentoDto("D",1L)))
        );
        assertThat(ex).hasMessageContaining("Error generando PDF de estadísticas de viajes")
                .hasCauseInstanceOf(RuntimeException.class);
    }

    @Test
    void testGenerarPdfEstadisticaOmnibusViajesLanzaRuntimeExceptionEnError() {
        when(thymeleaf.process(eq("estadisticas-omnibus-viajes-template"), any(Context.class)))
                .thenThrow(new RuntimeException("tpl ombus fallo"));

        RuntimeException ex = assertThrows(
                RuntimeException.class,
                () -> pdfService.generarPdfEstadisticaOmnibusViajes(List.of(new EstadisticaOmnibusDto("O",1L)))
        );
        assertThat(ex).hasMessageContaining("Error generando PDF de viajes por ómnibus")
                .hasCauseInstanceOf(RuntimeException.class);
    }

    @Test
    void testGenerarPdfEstadisticaOmnibusMantenimientosLanzaRuntimeExceptionEnError() {
        when(thymeleaf.process(eq("estadisticas-omnibus-mantenimientos-template"), any(Context.class)))
                .thenThrow(new RuntimeException("tpl ombus fallo"));

        RuntimeException ex = assertThrows(
                RuntimeException.class,
                () -> pdfService.generarPdfEstadisticaOmnibusMantenimientos(List.of(new EstadisticaOmnibusDto("O",1L)))
        );
        assertThat(ex).hasMessageContaining("Error generando PDF de mantenimientos por ómnibus")
                .hasCauseInstanceOf(RuntimeException.class);
    }

    @Test
    void testGenerarPdfEstadisticaPasajesLanzaRuntimeExceptionEnError() {
        when(thymeleaf.process(eq("estadisticas-pasajes-template"), any(Context.class)))
                .thenThrow(new RuntimeException("tpl pasajes fallo"));

        RuntimeException ex = assertThrows(
                RuntimeException.class,
                () -> pdfService.generarPdfEstadisticaPasajes(new EstadisticaPasajeDto("X",1L,0L,100.0,0.0))
        );
        assertThat(ex).hasMessageContaining("Error generando PDF de estadísticas de pasajes")
                .hasCauseInstanceOf(RuntimeException.class);
    }

    @Test
    void testGenerarPdfEstadisticaPasajesAgrupadoLanzaRuntimeExceptionEnError() {
        when(thymeleaf.process(eq("estadisticas-pasajes-agrupado-template"), any(Context.class)))
                .thenThrow(new RuntimeException("tpl agrupado fallo"));

        RuntimeException ex = assertThrows(
                RuntimeException.class,
                () -> pdfService.generarPdfEstadisticaPasajesAgrupado(List.of(new EstadisticaPasajeDto("Y",1L,0L,100.0,0.0)))
        );
        assertThat(ex).hasMessageContaining("Error generando PDF agrupado de pasajes")
                .hasCauseInstanceOf(RuntimeException.class);
    }

    @Test
    void testGenerarPdfEstadisticaUsuariosLanzaRuntimeExceptionEnError() {
        when(thymeleaf.process(eq("estadisticas-usuarios-template"), any(Context.class)))
                .thenThrow(new RuntimeException("tpl usuarios fallo"));

        RuntimeException ex = assertThrows(
                RuntimeException.class,
                () -> pdfService.generarPdfEstadisticaUsuarios(List.of(new EstadisticaUsuarioDto("U",1L)))
        );
        assertThat(ex).hasMessageContaining("Error generando PDF de estadísticas de usuarios")
                .hasCauseInstanceOf(RuntimeException.class);
    }

    @Test
    void testGenerarPdfComprasClientesLanzaRuntimeExceptionEnError() {
        when(thymeleaf.process(eq("estadisticas-compras-clientes-template"), any(Context.class)))
                .thenThrow(new RuntimeException("tpl compras fallo"));

        RuntimeException ex = assertThrows(
                RuntimeException.class,
                () -> pdfService.generarPdfComprasClientes(List.of(new EstadisticaClienteComprasDto("e@x",1L,java.math.BigDecimal.ONE)))
        );
        assertThat(ex).hasMessageContaining("Error generando PDF de top clientes")
                .hasCauseInstanceOf(RuntimeException.class);
    }
}