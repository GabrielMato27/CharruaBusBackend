package proyecto2025.charruabus.Dto.Estadisticas;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class EstadisticaPasajeDto {
    private String destino;
    private long vendidos;
    private long devueltos;
    private Double tasaVenta;      // en %
    private Double tasaDevolucion; // en %
}
