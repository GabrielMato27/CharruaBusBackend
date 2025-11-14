package proyecto2025.charruabus.Dto.Omnibus;

import jakarta.validation.constraints.AssertTrue;
import lombok.*;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FiltroBusquedaOmnibusDto {
    // filtro por matrícula (contiene, ignore case)
    private String matricula;
    // filtro por rango de asientos
    private Integer minAsientos;
    private Integer maxAsientos;
    // filtro por estado (activo/inactivo). Si es null, no filtra por estado
    private Boolean activo;
    // filtro por localidad de origen en la fecha de salida
    private Long localidadId;
    // rango de fechas para disponibilidad
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDateTime fechaHoraSalida;
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDateTime fechaHoraLlegada;

    @AssertTrue(message = "La fecha de llegada debe ser posterior a la fecha de salida")
    private boolean isFechasValidas() {
        if (fechaHoraSalida == null || fechaHoraLlegada == null) {
            return true;
        }
        return fechaHoraLlegada.isAfter(fechaHoraSalida);
    }
}
