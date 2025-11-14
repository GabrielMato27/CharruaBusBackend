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
import proyecto2025.charruabus.Dto.Localidad.AltaLocalidadDto;
import proyecto2025.charruabus.Dto.Localidad.FiltroBusquedaLocalidadDto;
import proyecto2025.charruabus.Dto.Localidad.LocalidadDto;
import proyecto2025.charruabus.Dto.Localidad.LocalidadNombreDepartamentoDto;
import proyecto2025.charruabus.Response.ApiResponse;
import proyecto2025.charruabus.Service.LocalidadService;

import java.io.IOException;
import java.util.List;

@Tag(
        name = "Localidades",
        description = "Operaciones para listar, consultar y crear localidades, así como obtener orígenes y destinos posibles"
)
@RestController
@RequestMapping("/localidades")
@RequiredArgsConstructor
public class LocalidadController {
    private final LocalidadService localidadService;

    // CU - 3.4.1. Alta individual de localidades
    @PostMapping
    @PreAuthorize("hasRole('VENDEDOR')")
    @Operation(summary = "Crear nueva localidad")
    public ResponseEntity<ApiResponse<LocalidadDto>> crear(@Valid @RequestBody AltaLocalidadDto dto) {
        LocalidadDto creada = localidadService.altaLocalidad(dto);
        ApiResponse<LocalidadDto> response = new ApiResponse<>(creada, "Localidad creada con éxito");
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }

    // CU - 3.4.2. Alta masiva de localidades
    @PostMapping(value = "/bulk", consumes = "multipart/form-data")
    @PreAuthorize("hasRole('VENDEDOR')")
    @Operation(summary = "Carga masiva de localidades desde CSV")
    public ResponseEntity<ApiResponse<BulkResponseDto>> altaMasiva(@RequestPart("file") MultipartFile file
    ) throws IOException, CsvValidationException {
        BulkResponseDto bulkResponseDto = localidadService.importarLocalidades(file);
        ApiResponse<BulkResponseDto> apiResponse = new ApiResponse<BulkResponseDto>(bulkResponseDto, "Archivo procesado exitosamente.");
        return ResponseEntity.ok(apiResponse);
    }

    @GetMapping
    @PreAuthorize("hasRole('VENDEDOR')")
    @Operation(summary = "Listar localidades paginadas")
    public ResponseEntity<Page<LocalidadDto>> listarPaginado(
            @ParameterObject @ModelAttribute FiltroBusquedaLocalidadDto filtro,
            @ParameterObject @PageableDefault(page = 0, size = 20, sort = "nombre", direction = Sort.Direction.ASC)
            Pageable pageable
    ) {
        Page<LocalidadDto> page = localidadService.listarPaginado(filtro, pageable);
        return ResponseEntity.ok(page);
    }

    @GetMapping("/all")
    @Operation(summary = "Listar todas las localidades (nombre y departamento)")
    public ResponseEntity<List<LocalidadNombreDepartamentoDto>> listarTodas() {
        List<LocalidadNombreDepartamentoDto> lista = localidadService.listarTodas();
        return ResponseEntity.ok(lista);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasRole('VENDEDOR')")
    @Operation(summary = "Obtener detalle de una localidad")
    public ResponseEntity<ApiResponse<LocalidadDto>> detalle(@PathVariable Long id) {
        LocalidadDto dto = localidadService.findById(id);
        ApiResponse<LocalidadDto> response =
                new ApiResponse<>(dto, "Localidad encontrada");
        return ResponseEntity.ok(response);
    }

    @GetMapping("/origenes-posibles")
    @Operation(summary = "Obtener localidades válidas como origen")
    public ResponseEntity<List<LocalidadNombreDepartamentoDto>> getLocalidadesOrigenValidas() {
        return ResponseEntity.ok(localidadService.obtenerLocalidadesOrigenValidas());
    }

    @GetMapping("/destinos-posibles/{idLocalidadOrigen}")
    @Operation(summary = "Obtener destinos posibles para un origen")
    public ResponseEntity<List<LocalidadNombreDepartamentoDto>> getDestinosPosibles(@PathVariable Long idLocalidadOrigen
    ) {
        return ResponseEntity.ok(localidadService.obtenerDestinosPosibles(idLocalidadOrigen));
    }
}