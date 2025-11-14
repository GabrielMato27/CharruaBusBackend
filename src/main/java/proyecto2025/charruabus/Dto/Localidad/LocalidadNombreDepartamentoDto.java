package proyecto2025.charruabus.Dto.Localidad;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class LocalidadNombreDepartamentoDto {
    private Long id;
    private String nombreConDepartamento;
}