package proyecto2025.charruabus.Dto.Omnibus;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AltaOmnibusDto {
    @NotBlank(message = "El nombre es obligatorio")
    private String matricula;
    @Min(value = 1, message = "Es necesario al menos ingresar algun asiento")
    @Max(value = 60, message = "La cantidad de asientos no puede superar 60")
    private int cantidadAsientos;
    @NotNull(message = "Una localidad inicial es obligatoria")
    private Long localidadId;
}
