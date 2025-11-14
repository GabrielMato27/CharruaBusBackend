package proyecto2025.charruabus.Helper;

import com.opencsv.bean.CsvBindByName;
import com.opencsv.bean.CsvDate;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import lombok.*;
import proyecto2025.charruabus.Validation.ValidPassword;

import java.time.LocalDate;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class UsuarioCsvRepresentation {
    @CsvBindByName(column = "email")
    @NotBlank(message = "El email es obligatorio")
    @Email(message = "El email debe tener un formato válido")
    private String email;

    @CsvBindByName(column = "password")
    @ValidPassword(message = "La contraseña debe tener al menos 8 caracteres e incluir al menos un dígito, una letra minúscula, una letra mayúscula y un carácter especial (por ejemplo: ! @ # $ % ^ & *).")
    private String password;

    @CsvBindByName(column = "nombre")
    @NotBlank(message = "El nombre es obligatorio")
    private String nombre;

    @CsvBindByName(column = "apellido")
    @NotBlank(message = "El apellido es obligatorio")
    private String apellido;

    /** Formato ISO: yyyy-MM-dd */
    @CsvBindByName(column = "fechaNacimiento")
    @NotNull(message = "La fecha de nacimiento es obligatoria")
    @Past(message = "La fecha de nacimiento debe ser anterior a hoy")
    @CsvDate("yyyy-MM-dd")
    private LocalDate fechaNacimiento;

    @CsvBindByName(column = "documento")
    @NotBlank(message = "El documento es obligatorio")
    private String documento;

    @CsvBindByName(column = "tipoDocumento")
    private String tipoDocumento;

    @CsvBindByName(column = "rol")
    @NotBlank(message = "El rol es obligatorio")
    private String rol;
}
