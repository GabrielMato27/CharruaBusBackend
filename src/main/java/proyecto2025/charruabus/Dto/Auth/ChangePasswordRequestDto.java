package proyecto2025.charruabus.Dto.Auth;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import proyecto2025.charruabus.Validation.ValidPassword;

@Data
public class ChangePasswordRequestDto {
    @NotBlank(message = "La contraseña actual es obligatoria")
    private String currentPassword;

    @NotBlank(message = "La contraseña es obligatoria")
    @ValidPassword(message = "La contraseña debe tener al menos 8 caracteres e incluir al menos un dígito, una letra minúscula, una letra mayúscula y un carácter especial (por ejemplo: ! @ # $ % ^ & *).")
    private String newPassword;

    @NotBlank(message = "La contraseña es obligatoria")
    @ValidPassword(message = "La contraseña debe tener al menos 8 caracteres e incluir al menos un dígito, una letra minúscula, una letra mayúscula y un carácter especial (por ejemplo: ! @ # $ % ^ & *).")
    private String confirmPassword;
}
