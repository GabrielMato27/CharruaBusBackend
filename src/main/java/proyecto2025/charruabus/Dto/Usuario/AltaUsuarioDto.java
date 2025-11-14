package proyecto2025.charruabus.Dto.Usuario;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import lombok.Builder;
import lombok.Data;
import org.hibernate.annotations.DynamicInsert;
import org.hibernate.annotations.DynamicUpdate;
import proyecto2025.charruabus.Type.TipoDocumento;
import proyecto2025.charruabus.Type.TipoRol;
import proyecto2025.charruabus.Validation.ValidPassword;

import java.time.LocalDate;

@Data
@DynamicInsert
@DynamicUpdate
@Builder
public class AltaUsuarioDto {
    @NotBlank(message = "El email es obligatorio")
    @Email(message = "El email no tiene un formato válido")
    private String email;

    @NotBlank(message = "La contraseña es obligatoria")
    @ValidPassword
    private String password;

    @NotBlank(message = "El nombre es obligatorio")
    private String nombre;

    @NotBlank(message = "El apellido es obligatorio")
    private String apellido;

    @Past(message = "La fecha de nacimiento debe ser anterior a hoy")
    @NotNull(message = "La fecha de nacimiento es obligatoria")
    private LocalDate fechaNacimiento;

    @NotBlank(message = "El documento es obligatorio")
    private String documento;

    private TipoDocumento tipoDocumento;

    @NotNull(message = "El rol es obligatorio")
    private TipoRol rol;
}
