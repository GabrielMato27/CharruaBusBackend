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
import proyecto2025.charruabus.Dto.ConfiguracionSistema.AltaConfiguracionDto;
import proyecto2025.charruabus.Dto.ConfiguracionSistema.ConfiguracionSistemaDto;
import proyecto2025.charruabus.Response.ApiResponse;
import proyecto2025.charruabus.Service.ConfiguracionSistemaService;

@Tag(
        name = "Configuraciones",
        description = "Operaciones CRUD sobre las configuraciones del sistema"
)
@RestController
@RequiredArgsConstructor
@RequestMapping("/configuraciones")
public class ConfiguracionSistemaController {
    private final ConfiguracionSistemaService configuracionSistemaService;

    // CU - 3.3.6. Administrar configuraciones del sistema
    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Listar configuraciones paginadas")
    public ResponseEntity<Page<ConfiguracionSistemaDto>> listar(
            @RequestParam(required = false) String nombre,
            @ParameterObject @PageableDefault(page = 0, size = 10, sort = "nombre", direction = Sort.Direction.ASC)
            Pageable pageable
    ) {
        Page<ConfiguracionSistemaDto> page = configuracionSistemaService.findAll(nombre, pageable);
        return ResponseEntity.ok(page);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Obtener detalle de una configuración por ID")
    public ResponseEntity<ApiResponse<ConfiguracionSistemaDto>> detalle(@PathVariable Long id) {
        ConfiguracionSistemaDto dto = configuracionSistemaService.findById(id);
        ApiResponse<ConfiguracionSistemaDto> response =
                new ApiResponse<ConfiguracionSistemaDto>(dto, "Configuración encontrada");
        return ResponseEntity.ok(response);
    }

    @GetMapping("/nombre/{nombre}")
    @Operation(summary = "Obtener detalle de una configuración por nombre")
    public ResponseEntity<ApiResponse<ConfiguracionSistemaDto>> detallePorNombre(
            @PathVariable String nombre
    ) {
        ConfiguracionSistemaDto dto = configuracionSistemaService.findByNombre(nombre);
        ApiResponse<ConfiguracionSistemaDto> response =
                new ApiResponse<>(dto, "Configuración encontrada");
        return ResponseEntity.ok(response);
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Crear una nueva configuración del sistema")
    public ResponseEntity<ApiResponse<ConfiguracionSistemaDto>> crear(@Valid @RequestBody AltaConfiguracionDto dto) {
        ConfiguracionSistemaDto creada = configuracionSistemaService.addConfiguracion(dto);
        ApiResponse<ConfiguracionSistemaDto> response =
                new ApiResponse<ConfiguracionSistemaDto>(creada, "Configuración creada con éxito");
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Actualizar una configuración existente")
    public ResponseEntity<ApiResponse<ConfiguracionSistemaDto>> actualizar(
            @PathVariable Long id,
            @Valid @RequestBody ConfiguracionSistemaDto dto
    ) {
        dto.setId(id);
        ConfiguracionSistemaDto actualizada = configuracionSistemaService.editConfiguracion(dto);
        ApiResponse<ConfiguracionSistemaDto> response =
                new ApiResponse<ConfiguracionSistemaDto>(actualizada, "Configuración actualizada con éxito");
        return ResponseEntity.ok(response);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Eliminar una configuración por ID")
    public ResponseEntity<ApiResponse<Void>> eliminar(@PathVariable Long id) {
        configuracionSistemaService.deleteConfiguracion(id);
        ApiResponse<Void> response = new ApiResponse<>(null, "Configuración eliminada con éxito");
        return ResponseEntity.ok(response);
    }
}