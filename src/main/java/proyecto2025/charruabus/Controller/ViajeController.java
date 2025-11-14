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
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import proyecto2025.charruabus.Dto.Pasaje.FiltroPasajeViajeDto;
import proyecto2025.charruabus.Dto.Pasaje.PasajeDto;
import proyecto2025.charruabus.Dto.Viaje.*;
import proyecto2025.charruabus.Response.ApiResponse;
import proyecto2025.charruabus.Service.PasajeService;
import proyecto2025.charruabus.Service.ViajeService;

import java.util.List;

@Tag(
        name = "Viajes",
        description = "Operaciones para gestionar viajes (solo VENDEDOR para crear; cualquier usuario autenticado para consulta)"
)
@RestController
@RequestMapping("/viajes")
@RequiredArgsConstructor
public class ViajeController {

    private final ViajeService viajeService;
    private final PasajeService pasajeService;

    @PostMapping
    @PreAuthorize("hasRole('VENDEDOR')")
    @Operation(summary = "Registrar un nuevo viaje")
    public ResponseEntity<ApiResponse<AltaViajeReponseDto>> altaViaje(@RequestBody AltaViajeDto dto) {
        AltaViajeReponseDto detalleViajeDto = viajeService.altaViaje(dto);
        ApiResponse<AltaViajeReponseDto> response = new ApiResponse<AltaViajeReponseDto>(detalleViajeDto, "Viaje registrado correctamente");
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }

    @GetMapping()
    @PreAuthorize("hasAnyRole('VENDEDOR')")
    @Operation(summary = "Buscar viajes por filtros")
    public ResponseEntity<Page<ViajeDto>> buscarViajes(
        @ParameterObject @ModelAttribute FiltroBusquedaViajeDto filtro,
        @ParameterObject @PageableDefault(page = 0, size = 20, sort = "fechaHoraSalida", direction = Sort.Direction.ASC)
        Pageable pageable
    ) {
        return ResponseEntity.ok(viajeService.buscarViajes(filtro, pageable));
    }

    // CU - 3.2.1. Listado y búsqueda de viajes disponibles
    @GetMapping("/disponibles")
    @PreAuthorize("hasAnyRole('VENDEDOR', 'CLIENTE')")
    @Operation(summary = "Buscar viajes disponibles por filtros")
    public ResponseEntity<Page<ViajeDisponibleDto>> buscarViajesDisponibles(
        @ParameterObject @ModelAttribute FiltroBusquedaViajeDisponibleDto filtro,
        @ParameterObject @PageableDefault(page = 0, size = 20, sort = "fechaHoraSalida", direction = Sort.Direction.ASC)
        Pageable pageable
    ) {
        return ResponseEntity.ok(viajeService.buscarViajesDisponibles(filtro, pageable));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('VENDEDOR', 'CLIENTE')")
    @Operation(summary = "Obtener detalle de un viaje por ID")
    public ResponseEntity<ApiResponse<DetalleViajeDto>> getViajeOmnibusConAsientos(@PathVariable Long id) {
        DetalleViajeDto dto = viajeService.obtenerDetalleViaje(id);
        ApiResponse<DetalleViajeDto> apiResponse = new ApiResponse<>(dto, "Viaje consultado exitosamente.");
        return ResponseEntity.ok(apiResponse);
    }

    // CU - 3.4.14. Listado de pasajes vendidos por viaje
    @GetMapping("/{viajeId}/pasajes")
    @PreAuthorize("hasRole('VENDEDOR')")
    @Operation(summary = "Listar pasajes vendidos de un viaje")
    public ResponseEntity<Page<PasajeDto>> listarPasajesPorViaje(
        @PathVariable Long viajeId,
        @ParameterObject @ModelAttribute FiltroPasajeViajeDto filtro,
        @ParameterObject @PageableDefault(page = 0, size = 20, sort = "viajeAsiento.asiento.numero", direction = Sort.Direction.ASC)
        Pageable pageable
    ) {
        Page<PasajeDto> pasajes = pasajeService.obtenerPasajesPorViaje(viajeId, filtro, pageable);
        return ResponseEntity.ok(pasajes);
    }

    @GetMapping("/{viajeId}/paradas")
    @PreAuthorize("hasAnyRole('VENDEDOR', 'CLIENTE')")
    @Operation(summary = "Listar paradas de un viaje")
    public ResponseEntity<List<ParadaDto>> listarParadasDeViaje(
        @PathVariable Long viajeId
    ) {
        List<ParadaDto> listaParadas = viajeService.obtenerParadasPorViaje(viajeId);
        return ResponseEntity.ok(listaParadas);
    }

    @PostMapping("/{id}/reasignar")
    @PreAuthorize("hasRole('VENDEDOR')")
    @Operation(summary = "Reasignar un viaje a un nuevo ómnibus")
    public ResponseEntity<ApiResponse<Void>> reasignarOmnibus(
        @PathVariable Long id,
        @Valid @RequestBody ReasignarRequestDto requestDto
    ) {
        viajeService.reasignarOmnibus(id, requestDto);
        return ResponseEntity.ok(new ApiResponse<>(null, "Viaje reasignado correctamente."));
    }

}