package proyecto2025.charruabus.Dto.Omnibus;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FiltroDisponibilidadViajeDto {
    @NotNull(message = "La localidad de origen es obligatoria")
    private Long origenId;

    @NotNull(message = "La localidad de destino es obligatoria")
    private Long destinoId;

    @NotNull(message = "La fecha de salida es obligatoria")
    @FutureOrPresent(message = "La fecha de salida debe ser presente o futura")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDateTime fechaHoraSalida;

    @NotNull(message = "La fecha de llegada es obligatoria")
    @Future(message = "La fecha de llegada llegada ser futura")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDateTime fechaHoraLlegada;

    @Builder.Default
    @NotNull
    private Integer minAsientos = 1;

    @AssertTrue(message = "La fecha de llegada debe ser posterior a la fecha de salida")
    private boolean isFechasValidas() {
        if (fechaHoraSalida == null || fechaHoraLlegada == null) {
            return true;
        }
        return fechaHoraLlegada.isAfter(fechaHoraSalida);
    }
}
