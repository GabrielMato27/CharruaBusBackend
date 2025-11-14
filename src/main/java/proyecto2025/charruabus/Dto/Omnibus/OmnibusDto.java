package proyecto2025.charruabus.Dto.Omnibus;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OmnibusDto {
    private Long id;
    private String matricula;
    private Integer capacidad;
    private String ubicacionActual;
    private boolean activo;
}
