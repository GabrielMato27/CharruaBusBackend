package proyecto2025.charruabus.Dto.Mantenimiento;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class MantenimientoDto {
    private Long idOmnibus;
    private String motivo;
    private LocalDateTime fechaInicio;
    private LocalDateTime fechaFin;
}
