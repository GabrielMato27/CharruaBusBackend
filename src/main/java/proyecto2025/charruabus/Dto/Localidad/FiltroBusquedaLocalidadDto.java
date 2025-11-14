package proyecto2025.charruabus.Dto.Localidad;

import lombok.*;
import proyecto2025.charruabus.Type.TipoDepartamento;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FiltroBusquedaLocalidadDto {
    private String nombre;
    private List<TipoDepartamento> departamentos;
}
