
package proyecto2025.charruabus.Dto.Viaje;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
public class ParadaProgramadaDto {
    private Long localidadId;
    private String nombreLocalidad;
    private LocalDateTime horaProgramada;
    private int orden;
}