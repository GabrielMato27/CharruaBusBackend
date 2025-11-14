package proyecto2025.charruabus.Dto.Viaje;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class ParadaDto {
    private Long id;
    private String nombreConDepartamento;
}
