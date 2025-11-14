package proyecto2025.charruabus.Dto.Estadisticas;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class EstadisticaViajePorDepartamentoDto {
    private String departamento;
    private long cantidadViajes;
}
