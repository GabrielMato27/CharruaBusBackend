package proyecto2025.charruabus.Dto.Estadisticas;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class EstadisticaUsuarioDto {
    private String tipo; // puede ser rol o categoria
    private long cantidad;
}