package proyecto2025.charruabus.Dto.Estadisticas;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class EstadisticaOmnibusDto {
    private String matricula;
    private long cantidad;
}
