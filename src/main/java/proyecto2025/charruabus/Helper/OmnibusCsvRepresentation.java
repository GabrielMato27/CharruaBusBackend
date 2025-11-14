package proyecto2025.charruabus.Helper;

import com.opencsv.bean.CsvBindByName;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class OmnibusCsvRepresentation {
    @CsvBindByName(column = "matricula")
    @NotBlank(message = "Matrícula es obligatoria")
    private String matricula;

    @CsvBindByName(column = "cantidadAsientos")
    @NotNull(message = "Cantidad de asientos es obligatoria")
    @Min(value = 1, message = "Debe haber al menos 1 asiento")
    @Max(value = 60, message = "La cantidad de asientos no puede superar 60")
    private Integer cantidadAsientos;

    @CsvBindByName(column = "localidadId")
    @NotNull(message = "Localidad inicial es obligatoria")
    private Long localidadId;
}
