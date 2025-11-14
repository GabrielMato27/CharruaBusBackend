package proyecto2025.charruabus.Dto.Viaje;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@AllArgsConstructor
public class ViajeDisponibleDto {
    private Long idViaje;
    private String origen;
    private String destino;
    private LocalDateTime fechaHoraSalida;
    private LocalDateTime fechaHoraLlegada;
    private int asientosDisponibles;
    private BigDecimal precioEstimado;
}

