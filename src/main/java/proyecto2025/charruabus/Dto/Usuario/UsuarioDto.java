package proyecto2025.charruabus.Dto.Usuario;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import proyecto2025.charruabus.Type.TipoCategoriaCliente;
import proyecto2025.charruabus.Type.TipoDocumento;
import proyecto2025.charruabus.Type.TipoRol;

import java.io.Serializable;
import java.time.LocalDate;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class UsuarioDto implements Serializable {
    private Long id;
    private String email;
    private String nombre;
    private String apellido;
    private LocalDate fechaNacimiento;
    private String documento;
    private TipoDocumento tipoDocumento;
    private TipoRol rol;
    private boolean activo;
    private TipoCategoriaCliente situacionLaboral;
}