package proyecto2025.charruabus.Controller;

import com.opencsv.exceptions.CsvValidationException;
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
import org.springframework.web.multipart.MultipartFile;
import proyecto2025.charruabus.Dto.Bulk.BulkResponseDto;
import proyecto2025.charruabus.Dto.MovimientoOmnibus.MovimientoOmnibusDto;
import proyecto2025.charruabus.Dto.Omnibus.*;
import proyecto2025.charruabus.Dto.Viaje.FiltroViajeOmnibusDto;
import proyecto2025.charruabus.Response.ApiResponse;
import proyecto2025.charruabus.Service.MovimientoOmnibusService;
import proyecto2025.charruabus.Service.OmnibusService;

import java.io.IOException;

@Tag(
        name = "Ómnibus",
        description = "Operaciones CRUD y gestión de movimientos de ómnibus (solo VENDEDORES / ADMIN)"
)
@PreAuthorize("hasRole('VENDEDOR')")
@RestController
@RequestMapping("/omnibus")
@RequiredArgsConstructor
public class OmnibusController {
    private final OmnibusService omnibusService;
    private final MovimientoOmnibusService movimientoService;

    // CU - 3.4.3. Alta individual de ómnibus
    @PostMapping
    @Operation(summary = "Crear un nuevo ómnibus")
    public ResponseEntity<ApiResponse<OmnibusDto>> crear(@Valid @RequestBody AltaOmnibusDto dto) {
        OmnibusDto creada = omnibusService.crearOmnibus(dto);
        ApiResponse<OmnibusDto> response = new ApiResponse<>(creada, "Omnibus creado con éxito");
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    // CU - 3.4.4. Alta masiva de ómnibus
    @PostMapping(value = "/bulk", consumes = "multipart/form-data")
    @Operation(summary = "Carga masiva de ómnibus desde archivo CSV")
    public ResponseEntity<ApiResponse<BulkResponseDto>> altaMasiva(@RequestPart("file") MultipartFile file
    ) throws IOException, CsvValidationException {
        BulkResponseDto bulkResponseDto = omnibusService.importarOmnibus(file);
        ApiResponse<BulkResponseDto> apiResponse = new ApiResponse<BulkResponseDto>(bulkResponseDto, "Archivo procesado exitosamente.");
        return ResponseEntity.ok(apiResponse);
    }

    // CU - 3.4.5. Listado y búsqueda de ómnibus
    @GetMapping()
    @Operation(summary = "Buscar ómnibus por filtro (paginado)")
    public ResponseEntity<Page<OmnibusDto>> buscarOmnibusPorFiltro(
        @ParameterObject @ModelAttribute @Valid FiltroBusquedaOmnibusDto filtro,
        @ParameterObject @PageableDefault(page = 0, size = 10, sort = "matricula", direction = Sort.Direction.ASC) Pageable pageable
    ) {
        return ResponseEntity.ok(omnibusService.buscarOmnibusPorFiltro(filtro, pageable));
    }

    // CU - 3.4.6. Editar estado de ómnibus
    @PatchMapping("/{id}/estado")
    @Operation(summary = "Activar o desactivar un ómnibus")
    public ResponseEntity<ApiResponse<OmnibusDto>> cambiarEstado(@PathVariable Long id, @RequestParam boolean activo
    ) {
        OmnibusDto dto = omnibusService.cambiarEstado(id, activo);
        ApiResponse<OmnibusDto> apiResponse = new ApiResponse<OmnibusDto>(dto, "Omnibus actualizado exitosamente.");
        return ResponseEntity.ok(apiResponse);
    }

    // CU - 3.4.11. Listado y búsqueda de viajes asignados a un ómnibus
    @GetMapping("/{omnibusId}/movimientos")
    @Operation(summary = "Ver movimientos (viajes) de un ómnibus (paginado)")
    public ResponseEntity<Page<MovimientoOmnibusDto>> listarViajes(
            @PathVariable Long omnibusId,
            @ParameterObject @ModelAttribute FiltroViajeOmnibusDto filtro,
            @ParameterObject @PageableDefault(page = 0, size = 20, sort = "fechaInicio", direction = Sort.Direction.ASC)
            Pageable pageable
    ) {
        Page<MovimientoOmnibusDto> page = movimientoService.findViajesPorFiltro(omnibusId, filtro, pageable);
        return ResponseEntity.ok(page);
    }

    @GetMapping("/disponibles")
    @Operation(summary = "Listar ómnibus disponibles para un viaje (paginado)")
    public ResponseEntity<Page<OmnibusDisponibleDto>> listarDisponibles(
        @ParameterObject @ModelAttribute @Valid FiltroDisponibilidadViajeDto criterios,
        @ParameterObject @PageableDefault(page = 0, size = 10, sort = "matricula", direction = Sort.Direction.ASC) Pageable pageable
    ) {
        Page<OmnibusDisponibleDto> page = omnibusService.listarDisponibles(criterios, pageable);
        return ResponseEntity.ok(page);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Obtener un ómnibus y sus asientos por ID")
    public ResponseEntity<ApiResponse<OmnibusConAsientosDto>> getOmnibusConAsientos(@PathVariable Long id) {
        OmnibusConAsientosDto dto = omnibusService.findByIdWithAsientos(id);
        ApiResponse<OmnibusConAsientosDto> apiResponse = new ApiResponse<>(dto, "Omnibus consultado exitosamente.");
        return ResponseEntity.ok(apiResponse);
    }
}