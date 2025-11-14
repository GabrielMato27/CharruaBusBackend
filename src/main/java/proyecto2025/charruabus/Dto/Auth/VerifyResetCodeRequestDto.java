package proyecto2025.charruabus.Dto.Auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.DynamicInsert;
import org.hibernate.annotations.DynamicUpdate;

@Data
@DynamicInsert
@DynamicUpdate
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class VerifyResetCodeRequestDto {
    @NotBlank(message = "El email es obligatorio")
    @Email
    private String email;
    @NotBlank(message = "El codigo de verificación es obligatorio")
    private String verificationCode;
}
