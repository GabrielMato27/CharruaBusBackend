package proyecto2025.charruabus.Controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import proyecto2025.charruabus.Dto.Compra.*;
import proyecto2025.charruabus.Response.ApiResponse;
import proyecto2025.charruabus.Service.CompraService;
import proyecto2025.charruabus.Service.JwtService;
import proyecto2025.charruabus.Type.TipoCancelacionCompra;
import proyecto2025.charruabus.Type.TipoDispositivo;

@Tag(
        name = "Compras",
        description = "Operaciones de compra de pasajes: iniciar, confirmar, cancelar, generar PDF, consultar historial y reembolsar (roles: CLIENTE, VENDEDOR, ADMIN)"
)
@RestController
@RequestMapping("/compras")
@RequiredArgsConstructor
public class CompraController {
    private final CompraService compraService;
    private final JwtService jwtService;

    @PostMapping
    @PreAuthorize("hasAnyRole('CLIENTE', 'VENDEDOR')")
    @Operation(summary = "Inicia el proceso de compra de uno o más pasajes y devuelve los datos para completar el pago.")
    public ResponseEntity<ApiResponse<CompraResponseDto>> iniciarCompra(
        @Valid @RequestBody CompraRequestDto dto,
        @AuthenticationPrincipal(expression="username") String username,
        @RequestHeader(HttpHeaders.AUTHORIZATION) String authHeader
    ) throws Exception {
        String token = authHeader.substring(7);
        TipoDispositivo tipoDispositivo = TipoDispositivo.valueOf(jwtService.extractDevice(token));

        CompraResponseDto resp = compraService.iniciarCompra(dto, username, tipoDispositivo);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(new ApiResponse<>(resp, "Compra iniciada"));
    }

    @GetMapping("/cliente/{clienteId}")
    @PreAuthorize("hasRole('CLIENTE')")
    @Operation(summary = "Muestra el historial de compras del cliente autenticado, con paginación y filtros.")
    public ResponseEntity<Page<CompraDto>> buscarHistorialCliente(
        @PathVariable Long clienteId,
        @AuthenticationPrincipal(expression="username") String username,
        @ParameterObject @ModelAttribute FiltroBusquedaCompraDto filtro,
        @ParameterObject @PageableDefault(page = 0, size = 20, sort = "fechaCompra", direction = Sort.Direction.DESC)
        Pageable pageable
    ) throws AccessDeniedException {
        Page<CompraDto> page = compraService.obtenerHistorialCompras(clienteId,username,filtro, pageable);
        return ResponseEntity.ok(page);
    }

    @GetMapping()
    @PreAuthorize("hasRole('VENDEDOR')")
    @Operation(summary = "Listado de todas las compras registradas en el sistema (para vendedores), con paginación y filtros opcionales.")
    public ResponseEntity<Page<CompraDto>> buscarConFiltro(
        @ParameterObject @ModelAttribute FiltroBusquedaCompraDto filtro,
        @ParameterObject @PageableDefault(page = 0, size = 20, sort = "fechaCompra", direction = Sort.Direction.DESC)
        Pageable pageable
    ) {
        Page<CompraDto> page = compraService.obtenerCompras(filtro, pageable);
        return ResponseEntity.ok(page);
    }

    @GetMapping("{id}")
    @PreAuthorize("hasAnyRole('CLIENTE', 'VENDEDOR')")
    @Operation(summary = "Devuelve el detalle completo de una compra (pasajes incluidos, montos y estado).")
    public ResponseEntity<ApiResponse<DetalleCompraDto>> detalle(
        @PathVariable Long id,
        @AuthenticationPrincipal(expression="username") String username)
    throws AccessDeniedException {
        DetalleCompraDto dto = compraService.obtenerDetalleCompra(id, username);

        return ResponseEntity
                .status(HttpStatus.OK)
                .body(new ApiResponse<>(dto, "Compra correctamente consultada"));
    }

    @GetMapping("/{id}/pdf")
    @PreAuthorize("hasAnyRole('CLIENTE', 'VENDEDOR')")
    @Operation(summary = "Genera y muestra en PDF el comprobante (ticket) de la compra indicada")
    public ResponseEntity<byte[]> descargarTicketPdf(
        @PathVariable Long id,
        @AuthenticationPrincipal(expression="username") String username)
    throws AccessDeniedException {
        // Invocar el servicio que genera el PDF
        byte[] pdfBytes = compraService.generarPdfCompra(id, username);

        // Devolver el PDF con cabeceras adecuadas
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        headers.set(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=compra-" + id + ".pdf");
        // Para descargarlo en lugar de mostrarlo inline:
        // headers.set(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=ticket-" + compra.getId() + ".pdf");

        return ResponseEntity
                .ok()
                .headers(headers)
                .body(pdfBytes);
    }

    @PostMapping("/confirmar")
    @PreAuthorize("hasAnyRole('CLIENTE', 'VENDEDOR')")
    @Operation(summary = "Confirma la compra de Stripe usando el session id proporcionado")
    public ResponseEntity<ApiResponse<CompraResponseDto>> confirmarCompra(@RequestBody ConfirmCompraRequestDto request) {
        CompraResponseDto resp = compraService.confirmarCompra(request.getSessionId());
        return ResponseEntity
                .ok(new ApiResponse<>(resp, "Compra confirmada exitosamente"));
    }

    @PostMapping("/cancelar")
    @PreAuthorize("hasAnyRole('CLIENTE', 'VENDEDOR')")
    @Operation(summary = "Cancela la compra de Stripe usando el session id proporcionado")
    public ResponseEntity<ApiResponse<CompraResponseDto>> cancelarCompra(@RequestBody CancelarCompraRequestDto request) {
        CompraResponseDto resp = compraService.cancelarCompra(request.getSessionId(), TipoCancelacionCompra.MANUAL);
        return ResponseEntity
                .ok(new ApiResponse<>(resp, "Compra cancelada exitosamente"));
    }

    @PostMapping("/{compraId}/reembolsar")
    @PreAuthorize("hasRole('VENDEDOR')")
    @Operation(summary = "Reembolsa la compra completa, y libera todos sus pasajes")
    public ResponseEntity<ApiResponse<String>> reembolsarCompra(@PathVariable Long compraId) {
        compraService.reembolsarCompra(compraId);
        return ResponseEntity.ok(new ApiResponse<>(null, "Compra reembolsada exitosamente"));
    }
}