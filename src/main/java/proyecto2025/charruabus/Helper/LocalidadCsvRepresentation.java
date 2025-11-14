package proyecto2025.charruabus.Helper;

import com.opencsv.bean.CsvBindByName;
import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class LocalidadCsvRepresentation {
    @CsvBindByName(column = "nombre")
    @NotBlank(message = "El nombre es obligatorio")
    private String nombre;

    @CsvBindByName(column = "departamento")
    @NotBlank(message = "El departamento es obligatorio")
    private String departamento;
}
