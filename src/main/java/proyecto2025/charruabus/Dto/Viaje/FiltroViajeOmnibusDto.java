package proyecto2025.charruabus.Dto.Viaje;

import jakarta.validation.constraints.AssertTrue;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import proyecto2025.charruabus.Type.TipoMovimientoOmnibus;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FiltroViajeOmnibusDto {
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDateTime fechaHoraSalida;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDateTime fechaHoraLlegada;

    private List<TipoMovimientoOmnibus> tipos;

    private Long origenId;

    private Long destinoId;

    @AssertTrue(message = "La fecha de llegada debe ser posterior a la fecha de salida")
    private boolean isFechasValidas() {
        if (fechaHoraSalida == null || fechaHoraLlegada == null) {
            return true;
        }
        return fechaHoraLlegada.isAfter(fechaHoraSalida);
    }
}