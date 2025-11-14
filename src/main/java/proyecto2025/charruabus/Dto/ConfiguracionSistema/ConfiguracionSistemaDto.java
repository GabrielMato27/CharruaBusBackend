package proyecto2025.charruabus.Dto.ConfiguracionSistema;

import jakarta.validation.constraints.AssertTrue;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ConfiguracionSistemaDto {
    private Long id;
    private String nombre;
    private Integer valorInt;
    private String valor;

    @AssertTrue(message = "Debe especificarse únicamente uno de los valores: valorInt o valor (string)")
    private boolean isExactlyOneValue() {
        boolean hasInt = valorInt != null;
        boolean hasString = valor != null && !valor.trim().isEmpty();
        return hasInt ^ hasString;    }
}
