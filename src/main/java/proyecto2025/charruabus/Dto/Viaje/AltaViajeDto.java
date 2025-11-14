
package proyecto2025.charruabus.Dto.Viaje;

import jakarta.validation.constraints.*;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
public class AltaViajeDto {
    @NotNull(message = "El id del ómnibus es obligatorio")
    private Long omnibusId;

    @NotNull(message = "La localidad de origen es obligatoria")
    private Long origenId;

    @NotNull(message = "La localidad de destino es obligatoria")
    private Long destinoId;

    @NotNull(message = "La fecha de salida es obligatoria")
    @FutureOrPresent(message = "La fecha de salida debe ser presente o futura")
    private LocalDateTime fechaHoraSalida;

    @NotNull(message = "La fecha de llegada es obligatoria")
    @Future(message = "La fecha de llegada llegada ser futura")
    private LocalDateTime fechaHoraLlegada;

    @NotNull(message = "El precio es obligatorio")
    @Positive(message = "El precio debe ser mayor que cero")
    private BigDecimal precio;

    private List<AltaParadaDto> paradas;

    private boolean confirm;

    @AssertTrue(message = "La fecha de llegada debe ser posterior a la fecha de salida")
    private boolean isFechasValidas() {
        if (fechaHoraSalida == null || fechaHoraLlegada == null) {
            return true;
        }
        return fechaHoraLlegada.isAfter(fechaHoraSalida);
    }
}