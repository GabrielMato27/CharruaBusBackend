package proyecto2025.charruabus.Controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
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
import proyecto2025.charruabus.Dto.Pasaje.FiltroBusquedaPasajeDto;
import proyecto2025.charruabus.Dto.Pasaje.PasajeDto;
import proyecto2025.charruabus.Response.ApiResponse;
import proyecto2025.charruabus.Service.PasajeService;

@Tag(
        name = "Pasajes",
        description = "Operaciones relacionadas con pasajes: descarga de ticket en PDF y listado del historial del cliente"
)
@RestController
@RequestMapping("/pasajes")
@RequiredArgsConstructor
public class PasajeController {
    private final PasajeService pasajeService;

    @GetMapping("/{id}/pdf")
    @PreAuthorize("hasAnyRole('CLIENTE','VENDEDOR')")
    @Operation(summary = "Genera y muestra en PDF el pasaje indicado.")
    public ResponseEntity<byte[]> descargarTicketPdf(@PathVariable Long id, @AuthenticationPrincipal(expression="username") String username) throws AccessDeniedException {
        // Invocar el servicio que genera el PDF
        byte[] pdfBytes = pasajeService.generarPasajePdf(id, username);

        // Devolver el PDF con cabeceras adecuadas
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        headers.set(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=pasaje-" + id + ".pdf");
        // Para descargarlo en lugar de mostrarlo inline:
        // headers.set(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=ticket-" + compra.getId() + ".pdf");

        return ResponseEntity
                .ok()
                .headers(headers)
                .body(pdfBytes);
    }

    @GetMapping("/cliente/{clienteId}")
    @PreAuthorize("hasRole('CLIENTE')")
    @Operation(summary = "Muestra el historial de pasajes del cliente autenticado, con paginación y filtros.")
    public ResponseEntity<Page<PasajeDto>> buscarHistorialCliente(
        @PathVariable Long clienteId,
        @AuthenticationPrincipal(expression="username") String username,
        @ParameterObject @ModelAttribute FiltroBusquedaPasajeDto filtro,
        @ParameterObject @PageableDefault(page = 0, size = 20, sort = "viajeAsiento.viaje.fechaHoraSalida", direction = Sort.Direction.DESC)
        Pageable pageable
    ) throws AccessDeniedException {
        Page<PasajeDto> page = pasajeService.obtenerHistorialPasajes(clienteId,username,filtro, pageable);
        return ResponseEntity.ok(page);
    }

    @PostMapping("/{pasajeId}/reembolsar")
    @PreAuthorize("hasRole('VENDEDOR')")
    @Operation(summary = "Reembolsa un pasaje individual (refund parcial) y libera su asiento")
    public ResponseEntity<ApiResponse<String>> reembolsarPasaje(@PathVariable Long pasajeId) {
        pasajeService.reembolsarPasaje(pasajeId);

        return ResponseEntity.ok(new ApiResponse<>(null, "Pasaje reembolsado exitosamente"));
    }

    @Operation(
            summary = "Devuelve el detalle completo de un pasaje."
    )
    @PreAuthorize("hasAnyRole('CLIENTE', 'VENDEDOR')")
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<PasajeDto>> obtenerDetalle(
            @PathVariable Long id,
            @AuthenticationPrincipal(expression="username") String username) throws AccessDeniedException {
        PasajeDto dto = pasajeService.obtenerDetallePasaje(id, username);

        return ResponseEntity
                .status(HttpStatus.OK)
                .body(new ApiResponse<>(dto, "Pasaje correctamente consultado"));
    }
}