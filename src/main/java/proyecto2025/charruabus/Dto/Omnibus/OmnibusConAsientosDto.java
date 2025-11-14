package proyecto2025.charruabus.Dto.Omnibus;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import proyecto2025.charruabus.Dto.Asiento.AsientoDto;

import java.util.List;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class OmnibusConAsientosDto {
    private Long id;
    private String matricula;
    private Integer capacidad;
    private boolean activo;
    private String ubicacionActual;
    private List<AsientoDto> asientos;
}