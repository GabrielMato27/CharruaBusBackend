package proyecto2025.charruabus.Controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import proyecto2025.charruabus.Dto.Estadisticas.*;
import proyecto2025.charruabus.Service.*;
import proyecto2025.charruabus.Type.TipoDepartamento;

import java.io.IOException;
import java.io.PrintWriter;
import java.time.LocalDate;
import java.util.List;

@Tag(
    name = "Estadísticas",
    description = "Endpoints para exportar y consultar estadísticas de viajes, usuarios, pasajes, compras y logueos")

@RestController
@RequiredArgsConstructor
public class EstadisticaController {

    private final PdfService pdfService;
    private final MovimientoOmnibusService movimientoOmnibusService;
    private final PasajeService pasajeService;
    private final UsuarioService usuarioService;
    private final CompraService compraService;
    private final TokenService tokenService;

    // CU - 3.3.5. Estadísticas de usuarios, con visualización gráfica
    // CU - 3.4.15. Estadísticas de viajes, ómnibus y pasajes, con visualización gráfica

    // 1 - Obtener cantidad de viajes por departamento y/o fechas (PAGINADO + ORDENABLE)
    // Ejemplo: GET /viajes/departamento?fechaInicio=2024-01-01&fechaFin=2024-12-31&origen=CANELONES&ordenarPor=departamento&ascendente=true&page=0&size=10
    @PreAuthorize("hasRole('VENDEDOR')")
    @Operation(summary = "Obtener cantidad de viajes por departamento (paginado y ordenable)")
    @GetMapping("/viajes/departamento")
    public ResponseEntity<Page<EstadisticaViajePorDepartamentoDto>> getEstadisticaViajesPorDepartamento(
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaInicio,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaFin,
        @RequestParam(required = false) TipoDepartamento origen,
        @RequestParam(required = false) TipoDepartamento destino,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "10") int size,
        @RequestParam(defaultValue = "departamento") String ordenarPor,
        @RequestParam(defaultValue = "true") boolean ascendente
    ) {
        Pageable pageable = PageRequest.of(page, size);
        Page<EstadisticaViajePorDepartamentoDto> resultado =
                movimientoOmnibusService.obtenerViajesPorDepartamentoPageable(
                        fechaInicio, fechaFin, origen, destino, ordenarPor, ascendente, pageable);
        return ResponseEntity.ok(resultado);
    }

    // 2 - Exportar viajes por departamento a CSV (ORDENABLE)
    // Ejemplo: GET /viajes/departamento/export/csv?fechaInicio=2024-01-01&fechaFin=2024-12-31&ordenarPor=cantidadViajes&ascendente=false
    @PreAuthorize("hasRole('VENDEDOR')")
    @Operation(summary = "Exportar cantidad de viajes por departamento a CSV (ordenable)")
    @GetMapping("/viajes/departamento/export/csv")
    public void exportCsvViajesPorDepartamento(
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaInicio,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaFin,
        @RequestParam(required = false) TipoDepartamento origen,
        @RequestParam(required = false) TipoDepartamento destino,
        @RequestParam(defaultValue = "departamento") String ordenarPor,
        @RequestParam(defaultValue = "true") boolean ascendente,
        HttpServletResponse response
    ) throws IOException {
        List<EstadisticaViajePorDepartamentoDto> datos =
                movimientoOmnibusService.obtenerViajesPorDepartamentoOrdenado(
                        fechaInicio, fechaFin, origen, destino, ordenarPor, ascendente);

        response.setContentType("text/csv");
        response.setHeader("Content-Disposition", "attachment; filename=viajes_departamento.csv");
        PrintWriter writer = response.getWriter();
        writer.println("Departamento,Cantidad de viajes");
        for (var d : datos) {
            writer.printf("%s,%d%n", d.getDepartamento(), d.getCantidadViajes());
        }
    }

    // 3 - Exportar viajes por departamento a PDF (ORDENABLE)
    // Ejemplo: GET /viajes/departamento/export/pdf?fechaInicio=2024-01-01&fechaFin=2024-12-31&origen=MONTEVIDEO&destino=SORIANO&ordenarPor=departamento&ascendente=true
    @PreAuthorize("hasRole('VENDEDOR')")
    @Operation(summary = "Exportar cantidad de viajes por departamento a PDF (ordenable)")
    @GetMapping("/viajes/departamento/export/pdf")
    public ResponseEntity<byte[]> exportPdfViajesPorDepartamento(
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaInicio,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaFin,
        @RequestParam(required = false) TipoDepartamento origen,
        @RequestParam(required = false) TipoDepartamento destino,
        @RequestParam(defaultValue = "departamento") String ordenarPor,
        @RequestParam(defaultValue = "true") boolean ascendente,
        HttpServletResponse response
    ) throws IOException {
        List<EstadisticaViajePorDepartamentoDto> datos =
                movimientoOmnibusService.obtenerViajesPorDepartamentoOrdenado(
                        fechaInicio, fechaFin, origen, destino, ordenarPor, ascendente);

        byte[] pdf = pdfService.generarPdfEstadisticaViajes(datos);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        headers.set(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=estadisticas_viajes.pdf");

        return ResponseEntity.ok().headers(headers).body(pdf);
    }

    // 4 - Obtener cantidad de viajes por ómnibus (PAGINADO + ORDENABLE)
    // Ejemplo: GET /omnibus/viajes?fechaInicio=2024-01-01&fechaFin=2024-12-31&ordenarPor=cantidad&ascendente=false&page=0&size=10
    @PreAuthorize("hasRole('VENDEDOR')")
    @Operation(summary = "Obtener cantidad de viajes por ómnibus (paginado y ordenable)")
    @GetMapping("/omnibus/viajes")
    public ResponseEntity<Page<EstadisticaOmnibusDto>> getViajesPorOmnibus(
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaInicio,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaFin,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "10") int size,
        @RequestParam(defaultValue = "matricula") String ordenarPor,
        @RequestParam(defaultValue = "true") boolean ascendente
    ) {
        Pageable pageable = PageRequest.of(page, size);
        Page<EstadisticaOmnibusDto> resultado =
                movimientoOmnibusService.obtenerCantidadViajesPorOmnibusPageable(
                        fechaInicio, fechaFin, ordenarPor, ascendente, pageable);
        return ResponseEntity.ok(resultado);
    }

    // 5 - Obtener cantidad de mantenimientos por ómnibus (PAGINADO + ORDENABLE)
    // Ejemplo: GET /omnibus/mantenimientos?fechaInicio=2024-01-01&fechaFin=2024-12-31&ordenarPor=cantidad&ascendente=false&page=0&size=10
    @PreAuthorize("hasRole('VENDEDOR')")
    @Operation(summary = "Obtener cantidad de mantenimientos por ómnibus (paginado y ordenable)")
    @GetMapping("/omnibus/mantenimientos")
    public ResponseEntity<Page<EstadisticaOmnibusDto>> getMantenimientosPorOmnibus(
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaInicio,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaFin,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "10") int size,
        @RequestParam(defaultValue = "matricula") String ordenarPor,
        @RequestParam(defaultValue = "true") boolean ascendente
    ) {
        Pageable pageable = PageRequest.of(page, size);
        Page<EstadisticaOmnibusDto> resultado =
                movimientoOmnibusService.obtenerCantidadMantenimientosPorOmnibusPageable(
                        fechaInicio, fechaFin, ordenarPor, ascendente, pageable);
        return ResponseEntity.ok(resultado);
    }

    // 6 - Exportar cantidad de viajes por ómnibus a PDF (ORDENABLE)
    // Ejemplo: GET /omnibus/viajes/export/pdf?fechaInicio=2024-01-01&fechaFin=2024-12-31&ordenarPor=cantidad&ascendente=false
    @PreAuthorize("hasRole('VENDEDOR')")
    @Operation(summary = "Exportar cantidad de viajes por ómnibus a PDF (ordenable)")
    @GetMapping("/omnibus/viajes/export/pdf")
    public ResponseEntity<byte[]> exportPdfViajesOmnibus(
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaInicio,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaFin,
        @RequestParam(defaultValue = "matricula") String ordenarPor,
        @RequestParam(defaultValue = "true") boolean ascendente,
        HttpServletResponse response
    ) throws IOException {
        List<EstadisticaOmnibusDto> datos =
            movimientoOmnibusService.obtenerCantidadViajesPorOmnibusOrdenado(fechaInicio, fechaFin, ordenarPor, ascendente);

        byte[] pdf = pdfService.generarPdfEstadisticaOmnibusViajes(datos);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        headers.set(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=estadisticas_viajes_omnibus.pdf");

        return ResponseEntity.ok().headers(headers).body(pdf);
    }

    // 7 - Exportar cantidad de viajes por ómnibus a CSV (ORDENABLE)
    // Ejemplo: GET /omnibus/viajes/export/csv?fechaInicio=2024-01-01&fechaFin=2024-12-31&ordenarPor=matricula&ascendente=true
    @PreAuthorize("hasRole('VENDEDOR')")
    @Operation(summary = "Exportar cantidad de viajes por ómnibus a CSV (ordenable)")
    @GetMapping("/omnibus/viajes/export/csv")
    public void exportCsvViajesOmnibus(
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaInicio,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaFin,
        @RequestParam(defaultValue = "matricula") String ordenarPor,
        @RequestParam(defaultValue = "true") boolean ascendente,
        HttpServletResponse response
    ) throws IOException {
        List<EstadisticaOmnibusDto> datos =
                movimientoOmnibusService.obtenerCantidadViajesPorOmnibusOrdenado(
                        fechaInicio, fechaFin, ordenarPor, ascendente);

        response.setContentType("text/csv");
        response.setHeader("Content-Disposition", "attachment; filename=viajes_omnibus.csv");

        PrintWriter writer = response.getWriter();
        writer.println("Matrícula,Cantidad de viajes");
        for (var d : datos) {
            writer.printf("%s,%d%n", d.getMatricula(), d.getCantidad());
        }
    }

    // 8 - Exportar cantidad de mantenimientos por ómnibus a CSV (ORDENABLE)
    //GET /omnibus/mantenimientos/export/csv?fechaInicio=2024-01-01&fechaFin=2024-12-31&ordenarPor=matricula&ascendente=true
    @PreAuthorize("hasRole('VENDEDOR')")
    @Operation(summary = "Exportar cantidad de mantenimientos por ómnibus a CSV (ordenable)")
    @GetMapping("/omnibus/mantenimientos/export/csv")
    public void exportCsvMantenimientosOmnibus(
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaInicio,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaFin,
        @RequestParam(defaultValue = "matricula") String ordenarPor,
        @RequestParam(defaultValue = "true") boolean ascendente,
        HttpServletResponse response
    ) throws IOException {
        List<EstadisticaOmnibusDto> datos =
                movimientoOmnibusService.obtenerCantidadMantenimientosPorOmnibusOrdenado(
                        fechaInicio, fechaFin, ordenarPor, ascendente);

        response.setContentType("text/csv");
        response.setHeader("Content-Disposition", "attachment; filename=mantenimientos_omnibus.csv");

        PrintWriter writer = response.getWriter();
        writer.println("Matrícula,Cantidad de mantenimientos");
        for (var d : datos) {
            writer.printf("%s,%d%n", d.getMatricula(), d.getCantidad());
        }
    }

    // 9 - Exportar cantidad de mantenimientos por ómnibus a PDF (ORDENABLE)
    //GET /omnibus/mantenimientos/export/pdf?fechaInicio=2024-01-01&fechaFin=2024-12-31&ordenarPor=cantidad&ascendente=false
    @PreAuthorize("hasRole('VENDEDOR')")
    @Operation(summary = "Exportar cantidad de mantenimientos por ómnibus a PDF (ordenable)")
    @GetMapping("/omnibus/mantenimientos/export/pdf")
    public ResponseEntity<byte[]> exportPdfMantenimientosOmnibus(
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaInicio,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaFin,
        @RequestParam(defaultValue = "matricula") String ordenarPor,
        @RequestParam(defaultValue = "true") boolean ascendente,
        HttpServletResponse response
    ) throws IOException {
        List<EstadisticaOmnibusDto> datos =
                movimientoOmnibusService.obtenerCantidadMantenimientosPorOmnibusOrdenado(
                        fechaInicio, fechaFin, ordenarPor, ascendente);

        byte[] pdf = pdfService.generarPdfEstadisticaOmnibusMantenimientos(datos);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        headers.set(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=estadisticas_mantenimientos_omnibus.pdf");

        return ResponseEntity.ok().headers(headers).body(pdf);
    }

    // 10 - Obtener estadísticas generales de pasajes (vendidos, devueltos, tasas)
    // Ejemplo: GET /pasajes/estadisticas?fechaInicio=2024-01-01&fechaFin=2024-12-31&origen=MONTEVIDEO&destino=CANELONES
    @PreAuthorize("hasRole('VENDEDOR')")
    @Operation(summary = "Obtener estadísticas generales de pasajes vendidos, devueltos y tasas")
    @GetMapping("/pasajes/estadisticas")
    public ResponseEntity<EstadisticaPasajeDto> getEstadisticaPasajes(
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaInicio,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaFin,
        @RequestParam(required = false) TipoDepartamento origen,
        @RequestParam(required = false) TipoDepartamento destino
    ) {
        var dto = pasajeService.obtenerEstadisticaPasajes(fechaInicio, fechaFin, origen, destino);
        return ResponseEntity.ok(dto);
    }

    // 11 - Exportar estadísticas de pasajes a CSV
    // Ejemplo: GET /pasajes/estadisticas/export/csv?fechaInicio=2024-01-01&destino=SALTO
    @PreAuthorize("hasRole('VENDEDOR')")
    @Operation(summary = "Exportar estadísticas generales de pasajes a CSV")
    @GetMapping("/pasajes/estadisticas/export/csv")
    public void exportEstadisticaPasajesCsv(
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaInicio,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaFin,
        @RequestParam(required = false) TipoDepartamento origen,
        @RequestParam(required = false) TipoDepartamento destino,
        HttpServletResponse response
    ) throws IOException {
        EstadisticaPasajeDto dto = pasajeService.obtenerEstadisticaPasajes(fechaInicio, fechaFin, origen, destino);

        response.setContentType("text/csv");
        response.setHeader("Content-Disposition", "attachment; filename=estadisticas_pasajes.csv");

        PrintWriter writer = response.getWriter();
        writer.println("Destino,Vendidos,Devueltos,TasaVenta,TasaDevolucion");
        writer.printf("%s,%d,%d,%.2f%%,%.2f%%%n",
                dto.getDestino(), dto.getVendidos(), dto.getDevueltos(),
                dto.getTasaVenta(), dto.getTasaDevolucion());
    }

    // 12 - Exportar estadísticas de pasajes a PDF
    // Ejemplo: GET /pasajes/estadisticas/export/pdf?fechaFin=2024-12-31
    @PreAuthorize("hasRole('VENDEDOR')")
    @Operation(summary = "Exportar estadísticas generales de pasajes a PDF")
    @GetMapping("/pasajes/estadisticas/export/pdf")
    public ResponseEntity<byte[]> exportEstadisticaPasajesPdf(
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaInicio,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaFin,
        @RequestParam(required = false) TipoDepartamento origen,
        @RequestParam(required = false) TipoDepartamento destino,
        HttpServletResponse response
    ) throws IOException {
        EstadisticaPasajeDto dto = pasajeService.obtenerEstadisticaPasajes(fechaInicio, fechaFin, origen, destino);

        byte[] pdf = pdfService.generarPdfEstadisticaPasajes(dto);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        headers.set(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=estadisticas_pasajes.pdf");

        return ResponseEntity.ok().headers(headers).body(pdf);
    }

    // 13 - Obtener pasajes agrupados por departamento (PAGINADO + ORDENABLE)
    // Ejemplo: GET /pasajes/estadisticas/agrupado?fechaInicio=2024-01-01&fechaFin=2024-12-31&ordenarPor=vendidos&ascendente=false&page=0&size=10
    @PreAuthorize("hasRole('VENDEDOR')")
    @Operation(summary = "Obtener pasajes agrupados por departamento (paginado y ordenable)")
    @GetMapping("/pasajes/estadisticas/agrupado")
    public ResponseEntity<Page<EstadisticaPasajeDto>> getEstadisticasAgrupadas(
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaInicio,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaFin,
        @RequestParam(required = false) TipoDepartamento origen,
        @RequestParam(required = false) TipoDepartamento destino,
        @RequestParam(defaultValue = "vendidos") String ordenarPor,
        @RequestParam(defaultValue = "true") boolean ascendente,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "10") int size
    ) {
        Pageable pageable = PageRequest.of(page, size);
        var resultado = pasajeService.obtenerAgrupadosPorDepartamentoPageable(
                fechaInicio, fechaFin, origen, destino, ordenarPor, ascendente, pageable
        );
        return ResponseEntity.ok(resultado);
    }

    // 14 - Exportar agrupado por departamento a CSV (ordenado)
    // Ejemplo: GET /pasajes/estadisticas/agrupado/export/csv?fechaInicio=2024-01-01&ordenarPor=destino&ascendente=true
    @PreAuthorize("hasRole('VENDEDOR')")
    @Operation(summary = "Exportar pasajes agrupados por departamento a CSV (ordenado)")
    @GetMapping("/pasajes/estadisticas/agrupado/export/csv")
    public void exportEstadisticasAgrupadasCsv(
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaInicio,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaFin,
        @RequestParam(required = false) TipoDepartamento origen,
        @RequestParam(required = false) TipoDepartamento destino,
        @RequestParam(defaultValue = "vendidos") String ordenarPor,
        @RequestParam(defaultValue = "true") boolean ascendente,
        HttpServletResponse response
    ) throws IOException {
        var datos = pasajeService.obtenerAgrupadosPorDepartamentoOrdenado(fechaInicio, fechaFin, origen, destino, ordenarPor, ascendente);

        response.setContentType("text/csv");
        response.setHeader("Content-Disposition", "attachment; filename=estadisticas_pasajes_agrupado.csv");

        PrintWriter writer = response.getWriter();
        writer.println("Departamento,Vendidos");
        for (var d : datos) {
            writer.printf("%s,%d%n", d.getDestino(), d.getVendidos());
        }
    }

    // 15 - Exportar agrupado por departamento a PDF (ordenado)
    // Ejemplo: GET /pasajes/estadisticas/agrupado/export/pdf?fechaInicio=2024-01-01&ordenarPor=vendidos&ascendente=false
    @PreAuthorize("hasRole('VENDEDOR')")
    @Operation(summary = "Exportar pasajes agrupados por departamento a PDF (ordenado)")
    @GetMapping("/pasajes/estadisticas/agrupado/export/pdf")
    public ResponseEntity<byte[]>  exportEstadisticasAgrupadasPdf(
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaInicio,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaFin,
        @RequestParam(required = false) TipoDepartamento origen,
        @RequestParam(required = false) TipoDepartamento destino,
        @RequestParam(defaultValue = "vendidos") String ordenarPor,
        @RequestParam(defaultValue = "true") boolean ascendente,
        HttpServletResponse response
    ) throws IOException {
        var datos = pasajeService.obtenerAgrupadosPorDepartamentoOrdenado(fechaInicio, fechaFin, origen, destino, ordenarPor, ascendente);
        byte[] pdf = pdfService.generarPdfEstadisticaPasajesAgrupado(datos);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        headers.set(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=estadisticas_pasajes_agrupado.pdf");

        return ResponseEntity.ok().headers(headers).body(pdf);
    }

    // 16 - Obtener cantidad de usuarios por tipo (PAGINADO + ORDENABLE)
    // Ejemplo: GET /usuarios/estadisticas/tipo?ordenarPor=tipo&ascendente=true&page=0&size=10
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Obtener cantidad de usuarios por tipo (rol o categoría) - paginado y ordenable")
    @GetMapping("/usuarios/estadisticas/tipo")
    public ResponseEntity<Page<EstadisticaUsuarioDto>> getUsuariosPorTipo(
            @RequestParam(defaultValue = "tipo") String ordenarPor,
            @RequestParam(defaultValue = "true") boolean ascendente,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        Pageable pageable = PageRequest.of(page, size);
        Page<EstadisticaUsuarioDto> resultado =
                usuarioService.obtenerCantidadUsuariosPorTipoPageable(ordenarPor, ascendente, pageable);
        return ResponseEntity.ok(resultado);
    }

    // 17 - Obtener clientes por compras (PAGINADO + ORDENABLE)
    // Ejemplo: GET /usuarios/estadisticas/compras-clientes?fechaInicio=2024-01-01&ordenarPor=totalGastado&ascendente=false&page=0&size=10
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Obtener clientes por cantidad de compras y gasto total (paginado y ordenable)")
    @GetMapping("/usuarios/estadisticas/compras-clientes")
    public ResponseEntity<Page<EstadisticaClienteComprasDto>> getComprasClientes(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaInicio,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaFin,
            @RequestParam(defaultValue = "totalGastado") String ordenarPor,
            @RequestParam(defaultValue = "false") boolean ascendente,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        Pageable pageable = PageRequest.of(page, size);
        Page<EstadisticaClienteComprasDto> resultado =
                compraService.obtenerComprasClientesPageable(fechaInicio, fechaFin, ordenarPor, ascendente, pageable);
        return ResponseEntity.ok(resultado);
    }

    // 18 - Exportar cantidad de usuarios por tipo a CSV
    // Ejemplo: GET /usuarios/estadisticas/tipo/export/csv
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Exportar cantidad de usuarios por tipo a CSV")
    @GetMapping("/usuarios/estadisticas/tipo/export/csv")
    public void exportUsuariosPorTipoCsv(HttpServletResponse response) throws IOException {
        List<EstadisticaUsuarioDto> datos = usuarioService.obtenerCantidadUsuariosPorTipo();

        response.setContentType("text/csv");
        response.setHeader("Content-Disposition", "attachment; filename=usuarios_por_tipo.csv");

        PrintWriter writer = response.getWriter();
        writer.println("Tipo,Cantidad");
        for (var d : datos) {
            writer.printf("%s,%d%n", d.getTipo(), d.getCantidad());
        }
    }

    // 19 - Exportar cantidad de usuarios por tipo a PDF
    // Ejemplo: GET /usuarios/estadisticas/tipo/export/pdf
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Exportar cantidad de usuarios por tipo a PDF")
    @GetMapping("/usuarios/estadisticas/tipo/export/pdf")
    public ResponseEntity<byte[]> exportUsuariosPorTipoPdf(HttpServletResponse response) throws IOException {
        List<EstadisticaUsuarioDto> datos = usuarioService.obtenerCantidadUsuariosPorTipo();
        byte[] pdf = pdfService.generarPdfEstadisticaUsuarios(datos);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        headers.set(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=usuarios_por_tipo.pdf");

        return ResponseEntity.ok().headers(headers).body(pdf);
    }

    // 20 - Exportar compras por cliente CSV
    // Ejemplo: GET /usuarios/estadisticas/compras-clientes/export/csv?fechaInicio=2024-01-01
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Exportar compras realizadas por clientes a CSV")
    @GetMapping("/usuarios/estadisticas/compras-clientes/export/csv")
    public void exportTopClientesCsv(
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaInicio,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaFin,
        HttpServletResponse response
    ) throws IOException {
        List<EstadisticaClienteComprasDto> datos = compraService.obtenerComprasClientes(fechaInicio, fechaFin);

        response.setContentType("text/csv");
        response.setHeader("Content-Disposition", "attachment; filename=compras_clientes.csv");

        PrintWriter writer = response.getWriter();
        writer.println("Email,Cantidad de Pasajes,Total Gastado (UYU)");
        for (var d : datos) {
            writer.printf("%s,%d,%.2f%n", d.getEmail(), d.getCantidadPasajes(), d.getTotalGastado());
        }
    }

    // 21 - Exportar compras por cliente a PDF
    // Ejemplo: GET /usuarios/estadisticas/compras-clientes/export/pdf?fechaInicio=2024-01-01
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Exportar compras realizadas por clientes a PDF")
    @GetMapping("/usuarios/estadisticas/compras-clientes/export/pdf")
    public ResponseEntity<byte[]> exportTopClientesPdf(
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaInicio,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaFin,
        HttpServletResponse response
    ) throws IOException {
        List<EstadisticaClienteComprasDto> datos = compraService.obtenerComprasClientes(fechaInicio, fechaFin);
        byte[] pdf = pdfService.generarPdfComprasClientes(datos);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        headers.set(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=compras_clientes.pdf");

        return ResponseEntity.ok().headers(headers).body(pdf);
    }

    // 22 - Obtener cantidad de logueos por usuario (PAGINADO)
    // Ejemplo: GET /usuarios/estadisticas/logueos?fechaInicio=2024-01-01&page=0&size=10
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Obtener cantidad de logueos por usuario (paginado)")
    @GetMapping("/usuarios/estadisticas/logueos")
    public ResponseEntity<Page<EstadisticaLogueosDto>> getEstadisticaLogueos(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaInicio,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaFin,
            @RequestParam(defaultValue = "email") String ordenarPor,
            @RequestParam(defaultValue = "true") boolean ascendente,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        Pageable pageable = PageRequest.of(page, size);
        Page<EstadisticaLogueosDto> resultado =
                tokenService.obtenerEstadisticaLogueosPageable(fechaInicio, fechaFin, ordenarPor, ascendente, pageable);
        return ResponseEntity.ok(resultado);
    }

    // 23 - Exportar logueos por usuario a CSV
    // Ejemplo: GET /usuarios/estadisticas/logueos/export/csv?fechaInicio=2024-01-01
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Exportar cantidad de logueos por usuario a CSV")
    @GetMapping("/usuarios/estadisticas/logueos/export/csv")
    public void exportLogueosCsv(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaInicio,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaFin,
            HttpServletResponse response
    ) throws IOException {
        List<EstadisticaLogueosDto> datos = tokenService.obtenerEstadisticaLogueos(fechaInicio, fechaFin);

        response.setContentType("text/csv");
        response.setHeader("Content-Disposition", "attachment; filename=usuarios_logueados.csv");

        PrintWriter writer = response.getWriter();
        writer.println("Email,Cantidad de logueos");
        for (var d : datos) {
            writer.printf("%s,%d%n", d.getEmail(), d.getCantidadLogueos());
        }
    }

    // 24 - Exportar logueos por usuario a PDF
    // Ejemplo: GET /usuarios/estadisticas/logueos/export/pdf?fechaInicio=2024-01-01
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Exportar cantidad de logueos por usuario a PDF")
    @GetMapping("/usuarios/estadisticas/logueos/export/pdf")
    public ResponseEntity<byte[]> exportLogueosPdf(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaInicio,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaFin,
            HttpServletResponse response
    ) throws IOException {
        List<EstadisticaLogueosDto> datos = tokenService.obtenerEstadisticaLogueos(fechaInicio, fechaFin);
        byte[] pdf = pdfService.generarPdfEstadisticaLogueos(datos);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        headers.set(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=usuarios_logueados.pdf");

        return ResponseEntity.ok().headers(headers).body(pdf);
    }
}