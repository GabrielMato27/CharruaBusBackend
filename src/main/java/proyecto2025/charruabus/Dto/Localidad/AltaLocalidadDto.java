package proyecto2025.charruabus.Dto.Localidad;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;
import proyecto2025.charruabus.Type.TipoDepartamento;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AltaLocalidadDto {
    @NotBlank(message = "El nombre es obligatorio")
    private String nombre;
    @NotNull(message = "El departamento es obligatorio")
    private TipoDepartamento departamento;
}
