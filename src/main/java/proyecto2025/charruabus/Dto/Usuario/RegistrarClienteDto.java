package proyecto2025.charruabus.Dto.Usuario;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.DynamicInsert;
import org.hibernate.annotations.DynamicUpdate;
import proyecto2025.charruabus.Type.TipoCategoriaCliente;
import proyecto2025.charruabus.Type.TipoDocumento;
import proyecto2025.charruabus.Validation.ValidPassword;

import java.time.LocalDate;

@Data
@DynamicInsert
@DynamicUpdate
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RegistrarClienteDto {
    @NotBlank(message = "El email es obligatorio")
    @Email(message = "El email no tiene un formato válido")
    private String email;

    @NotBlank(message = "La contraseña es obligatoria")
    @ValidPassword(message = "La contraseña debe tener al menos 8 caracteres e incluir al menos un dígito, una letra minúscula, una letra mayúscula y un carácter especial (por ejemplo: ! @ # $ % ^ & *).")
    private String password;

    @NotBlank(message = "El nombre es obligatorio")
    private String nombre;

    @NotBlank(message = "El apellido es obligatorio")
    private String apellido;

    @Past(message = "La fecha de nacimiento debe ser anterior a hoy")
    private LocalDate fechaNacimiento;

    @NotBlank(message = "El documento es obligatorio")
    private String documento;

    private TipoDocumento tipoDocumento;

    @NotNull(message = "La situación laboral es obligatoria")
    private TipoCategoriaCliente situacionLaboral;
}
