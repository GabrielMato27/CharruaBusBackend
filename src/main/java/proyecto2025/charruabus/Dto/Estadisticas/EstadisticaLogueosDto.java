package proyecto2025.charruabus.Dto.Estadisticas;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class EstadisticaLogueosDto {
    private String email;
    private long cantidadLogueos;
}