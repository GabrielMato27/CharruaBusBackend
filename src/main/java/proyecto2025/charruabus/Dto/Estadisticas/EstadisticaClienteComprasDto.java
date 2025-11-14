package proyecto2025.charruabus.Dto.Estadisticas;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.math.BigDecimal;

@Data
@AllArgsConstructor
public class EstadisticaClienteComprasDto {
    private String email;
    private long cantidadPasajes;
    private BigDecimal totalGastado;
}
