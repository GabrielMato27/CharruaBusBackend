package proyecto2025.charruabus.Dto.Viaje;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class ReasignarRequestDto {
    @NotNull
    private Long nuevoOmnibusId;
    private boolean confirm = false;
}