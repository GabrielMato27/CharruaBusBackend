package proyecto2025.charruabus.Dto.Viaje;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class AltaParadaDto {
    @NotNull(message = "La localidad de la parada es obligatoria")
    private Long localidadId;
    @NotNull(message = "Es necesario indicar un orden")
    @Positive
    private int orden;
}
