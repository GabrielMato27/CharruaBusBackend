package proyecto2025.charruabus.Dto.Auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import proyecto2025.charruabus.Validation.ValidPassword;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class ResetPasswordRequestDto {
    @NotBlank(message = "El email es obligatorio")
    @Email
    private String email;

    @NotBlank
    private String verificationCode;

    @NotBlank(message = "La contraseña es obligatoria")
    @ValidPassword(message = "La contraseña debe tener al menos 8 caracteres e incluir al menos un dígito, una letra minúscula, una letra mayúscula y un carácter especial (por ejemplo: ! @ # $ % ^ & *).")
    private String newPassword;

    @NotBlank(message = "La contraseña es obligatoria")
    @ValidPassword(message = "La contraseña debe tener al menos 8 caracteres e incluir al menos un dígito, una letra minúscula, una letra mayúscula y un carácter especial (por ejemplo: ! @ # $ % ^ & *).")
    private String confirmPassword;
}
