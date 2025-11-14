package proyecto2025.charruabus.Dto.Usuario;

import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import proyecto2025.charruabus.Type.TipoCategoriaCliente;
import proyecto2025.charruabus.Type.TipoDocumento;

import java.time.LocalDate;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class EditarUsuarioDto {
    @NotBlank
    private String nombre;
    @NotBlank
    private String apellido;
    @Past(message = "La fecha de nacimiento debe ser anterior a hoy")
    private LocalDate fechaNacimiento;
    @NotNull
    private TipoDocumento tipoDocumento;
    @NotBlank
    private String documento;
    // campos de Cliente (opcionales)
    private TipoCategoriaCliente situacionLaboral;
}
