package proyecto2025.charruabus.Dto.Usuario;

import lombok.*;
import proyecto2025.charruabus.Type.TipoRol;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FiltroBusquedaUsuarioDto {
    private String nombre;
    private String apellido;
    private String documento;
    private String email;
    private List<TipoRol> roles;
    private Boolean activo;
}
