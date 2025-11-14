package proyecto2025.charruabus.Controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import proyecto2025.charruabus.Dto.Mantenimiento.AsignarMantenimientoDto;
import proyecto2025.charruabus.Dto.Mantenimiento.MantenimientoDto;
import proyecto2025.charruabus.Response.ApiResponse;
import proyecto2025.charruabus.Service.MantenimientoService;

@Tag(
        name = "Mantenimientos",
        description = "Operaciones para asignar y gestionar mantenimientos de ómnibus"
)
@PreAuthorize("hasRole('VENDEDOR')")
@RestController
@RequestMapping("/mantenimientos")
@RequiredArgsConstructor
public class MantenimientoController {
    private final MantenimientoService mantenimientoService;

    // CU - 3.4.7. Asignar mantenimiento a ómnibus
    @PostMapping
    @Operation(summary = "Asignar un nuevo mantenimiento a un ómnibus")
    public ResponseEntity<ApiResponse<MantenimientoDto>> asignarMantenimiento(@Valid @RequestBody AsignarMantenimientoDto dto) {
        MantenimientoDto mantenimientoDto = mantenimientoService.asignarMantenimiento(dto);
        ApiResponse<MantenimientoDto> response = new ApiResponse<>(mantenimientoDto, "Mantenimiento creado con éxito");
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }
}