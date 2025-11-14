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
import proyecto2025.charruabus.Dto.MovimientoOmnibus.AltaViajeExpresoDto;
import proyecto2025.charruabus.Dto.MovimientoOmnibus.MovimientoOmnibusDto;
import proyecto2025.charruabus.Response.ApiResponse;
import proyecto2025.charruabus.Service.MovimientoOmnibusService;

@Tag(
        name = "Movimiento Ómnibus",
        description = "Operaciones para registrar viajes de ómnibus (solo VENDEDORES)"
)
@PreAuthorize("hasRole('VENDEDOR')")
@RestController
@RequestMapping("/movimiento-omnibus")
@RequiredArgsConstructor
public class MovimientoOmnibusController {

    private final MovimientoOmnibusService movimientoOmnibusService;

    // CU - 3.4.9. Alta de viaje expreso
    @PostMapping("/expreso")
    @Operation(summary = "Registrar un nuevo viaje expreso de ómnibus")
    public ResponseEntity<ApiResponse<MovimientoOmnibusDto>> registrarViajeExpreso(@Valid @RequestBody AltaViajeExpresoDto dto) {
        MovimientoOmnibusDto movimientoOmnibusDto = movimientoOmnibusService.registrarViajeExpreso(dto);
        ApiResponse<MovimientoOmnibusDto> response = new ApiResponse<MovimientoOmnibusDto>(movimientoOmnibusDto, "Viaje expreso registrado correctamente");
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }
}