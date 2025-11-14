package proyecto2025.charruabus.Service;

import com.openhtmltopdf.pdfboxout.PdfRendererBuilder;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;
import proyecto2025.charruabus.Dto.Estadisticas.*;
import proyecto2025.charruabus.Model.Compra;
import proyecto2025.charruabus.Model.Pasaje;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.util.Base64;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class PdfService {
    private final TemplateEngine thymeleaf;

    //Genera el PDF del ticket en memoria y devuelve el array de bytes.
    public byte[] generarPdfCompra(Compra compra, Map<Long, List<Pasaje>> itinerarios) {
        try {
            // Renderizar HTML con Thymeleaf
            ClassPathResource img = new ClassPathResource("static/images/logo_CharruaBus.png");
            byte[] bytes = img.getInputStream().readAllBytes();
            String logoBase64 = Base64.getEncoder().encodeToString(bytes);

            Context ctx = new Context();
            ctx.setVariable("compra", compra);
            ctx.setVariable("itinerarios", itinerarios);
            ctx.setVariable("logoBase64", logoBase64);

            String html = thymeleaf.process("ticket-template", ctx);

            // Renderizar PDF en un ByteArrayOutputStream
            String baseUri = this.getClass()
                    .getResource("/static/")
                    .toExternalForm();
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            PdfRendererBuilder builder = new PdfRendererBuilder();
            builder.withHtmlContent(html, baseUri);
            builder.toStream(baos);
            builder.run();
            return baos.toByteArray();
        } catch (Exception e) {
            throw new RuntimeException("Error generando PDF para compra " + compra.getId(), e);
        }
    }

    public byte[] generarPdfPasaje(Compra compra, Pasaje pasaje) {
        try {
            // Renderizar HTML con Thymeleaf
            ClassPathResource img = new ClassPathResource("static/images/logo_CharruaBus.png");
            byte[] bytes = img.getInputStream().readAllBytes();
            String logoBase64 = Base64.getEncoder().encodeToString(bytes);

            Context ctx = new Context();
            ctx.setVariable("compra", compra);
            ctx.setVariable("pasaje", pasaje);
            ctx.setVariable("logoBase64", logoBase64);

            String html = thymeleaf.process("ticket-detail-template", ctx);

            // Renderizar PDF en un ByteArrayOutputStream
            String baseUri = this.getClass()
                    .getResource("/static/")
                    .toExternalForm();
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            PdfRendererBuilder builder = new PdfRendererBuilder();
            builder.withHtmlContent(html, baseUri);
            builder.toStream(baos);
            builder.run();
            return baos.toByteArray();
        } catch (Exception e) {
            throw new RuntimeException("Error generando PDF para pasaje " + compra.getId(), e);
        }
    }

    // Estadísticas
    // ENDPOINT 3 - Exportar viajes por departamento a PDF
    public byte[] generarPdfEstadisticaViajes(List<EstadisticaViajePorDepartamentoDto> datos) {
        try {
            Context ctx = new Context();
            ctx.setVariable("datos", datos);

            String html = thymeleaf.process("estadisticas-viajes-template", ctx);

            String baseUri = new File(".").toURI().toString();

            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            PdfRendererBuilder builder = new PdfRendererBuilder();
            builder.withHtmlContent(html, baseUri);
            builder.toStream(baos);
            builder.run();

            return baos.toByteArray();
        } catch (Exception e) {
            throw new RuntimeException("Error generando PDF de estadísticas de viajes", e);
        }
    }

    // ENDPOINT 6 - Exportar cantidad de viajes por ómnibus a PDF
    public byte[] generarPdfEstadisticaOmnibusViajes(List<EstadisticaOmnibusDto> datos) {
        try {
            Context ctx = new Context();
            ctx.setVariable("datos", datos);

            String html = thymeleaf.process("estadisticas-omnibus-viajes-template", ctx);

            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            PdfRendererBuilder builder = new PdfRendererBuilder();
            builder.withHtmlContent(html, null);
            builder.toStream(baos);
            builder.run();

            return baos.toByteArray();
        } catch (Exception e) {
            throw new RuntimeException("Error generando PDF de viajes por ómnibus", e);
        }
    }

    // ENDPOINT 9 - Exportar cantidad de mantenimientos por ómnibus a PDF
    public byte[] generarPdfEstadisticaOmnibusMantenimientos(List<EstadisticaOmnibusDto> datos) {
        try {
            Context ctx = new Context();
            ctx.setVariable("datos", datos);

            String html = thymeleaf.process("estadisticas-omnibus-mantenimientos-template", ctx);

            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            PdfRendererBuilder builder = new PdfRendererBuilder();
            builder.withHtmlContent(html, null);
            builder.toStream(baos);
            builder.run();

            return baos.toByteArray();
        } catch (Exception e) {
            throw new RuntimeException("Error generando PDF de mantenimientos por ómnibus", e);
        }
    }

    // ENDPOINT 12 - Exportar estadísticas generales de pasajes a PDF
    public byte[] generarPdfEstadisticaPasajes(EstadisticaPasajeDto dto) {
        try {
            Context ctx = new Context();
            ctx.setVariable("dto", dto);

            String html = thymeleaf.process("estadisticas-pasajes-template", ctx);

            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            PdfRendererBuilder builder = new PdfRendererBuilder();
            builder.withHtmlContent(html, null);
            builder.toStream(baos);
            builder.run();

            return baos.toByteArray();
        } catch (Exception e) {
            throw new RuntimeException("Error generando PDF de estadísticas de pasajes", e);
        }
    }

    // ENDPOINT 15 - Exportar pasajes agrupados por departamento a PDF
    public byte[] generarPdfEstadisticaPasajesAgrupado(List<EstadisticaPasajeDto> datos) {
        try {
            Context ctx = new Context();
            ctx.setVariable("datos", datos);

            String html = thymeleaf.process("estadisticas-pasajes-agrupado-template", ctx);

            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            PdfRendererBuilder builder = new PdfRendererBuilder();
            builder.withHtmlContent(html, null);
            builder.toStream(baos);
            builder.run();

            return baos.toByteArray();
        } catch (Exception e) {
            throw new RuntimeException("Error generando PDF agrupado de pasajes", e);
        }
    }

    // ENDPOINT 19 - Exportar cantidad de usuarios por tipo a PDF
    public byte[] generarPdfEstadisticaUsuarios(List<EstadisticaUsuarioDto> datos) {
        try {
            Context ctx = new Context();
            ctx.setVariable("datos", datos);

            String html = thymeleaf.process("estadisticas-usuarios-template", ctx);
            String baseUri = new File(".").toURI().toString();

            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            PdfRendererBuilder builder = new PdfRendererBuilder();
            builder.withHtmlContent(html, baseUri);
            builder.toStream(baos);
            builder.run();

            return baos.toByteArray();
        } catch (Exception e) {
            throw new RuntimeException("Error generando PDF de estadísticas de usuarios", e);
        }
    }

    // ENDPOINT 21 - Exportar compras por cliente a PDF
    public byte[] generarPdfComprasClientes(List<EstadisticaClienteComprasDto> datos) {
        try {
            Context ctx = new Context();
            ctx.setVariable("datos", datos);

            String html = thymeleaf.process("estadisticas-compras-clientes-template", ctx);
            String baseUri = new File(".").toURI().toString();

            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            PdfRendererBuilder builder = new PdfRendererBuilder();
            builder.withHtmlContent(html, baseUri);
            builder.toStream(baos);
            builder.run();

            return baos.toByteArray();
        } catch (Exception e) {
            throw new RuntimeException("Error generando PDF de top clientes", e);
        }
    }

    // ENDPOINT 24 - Exportar cantidad de logueos por usuario a PDF
    public byte[] generarPdfEstadisticaLogueos(List<EstadisticaLogueosDto> datos) {
        try {
            Context ctx = new Context();
            ctx.setVariable("datos", datos);

            String html = thymeleaf.process("estadisticas-logueos-template", ctx);
            String baseUri = new File(".").toURI().toString();

            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            PdfRendererBuilder builder = new PdfRendererBuilder();
            builder.withHtmlContent(html, baseUri);
            builder.toStream(baos);
            builder.run();

            return baos.toByteArray();
        } catch (Exception e) {
            throw new RuntimeException("Error generando PDF de estadísticas de logueos", e);
        }
    }
}
