package proyecto2025.charruabus.Dto.Localidad;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LocalidadDto {
    private Long id;
    private String nombre;
    private String departamento;
}
