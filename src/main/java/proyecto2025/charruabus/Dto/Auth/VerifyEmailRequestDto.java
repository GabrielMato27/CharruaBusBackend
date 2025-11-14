package proyecto2025.charruabus.Dto.Auth;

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
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class VerifyEmailRequestDto {
    @NotBlank(message = "El email es obligatorio")
    private String email;
    @NotBlank(message = "El codigo de verificación es obligatorio")
    private String verificationCode;
}
