package proyecto2025.charruabus.Dto.Auth;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class ResendVerificationRequestDto {
    @NotBlank(message = "El email es obligatorio")
    private String email;
}
