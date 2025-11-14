package proyecto2025.charruabus.Dto.MovimientoOmnibus;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AltaViajeExpresoDto {
    @NotNull(message = "El id del ómnibus es obligatorio")
    private Long omnibusId;

    @NotNull(message = "La localidad de destino es obligatoria")
    private Long destinoId;

    @NotNull(message = "La fecha de salida es obligatoria")
    @FutureOrPresent(message = "La fecha de salida debe ser presente o futura")
    private LocalDateTime fechaHoraSalida;

    @NotNull(message = "La fecha de llegada es obligatoria")
    @Future(message = "La fecha de llegada llegada ser futura")
    private LocalDateTime fechaHoraLlegada;

    private boolean confirm;

    @AssertTrue(message = "La fecha de llegada debe ser posterior a la fecha de salida")
    private boolean isFechasValidas() {
        if (fechaHoraSalida == null || fechaHoraLlegada == null) {
            return true;
        }
        return fechaHoraLlegada.isAfter(fechaHoraSalida);
    }
}
