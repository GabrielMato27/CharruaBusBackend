
package proyecto2025.charruabus.Dto.Viaje;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
public class AltaViajeReponseDto {
    private List<ParadaProgramadaDto> paradas;
    private LocalDateTime fechaHoraSalida;
    private LocalDateTime fechaHoraLlegada;
    private BigDecimal precioTotal;
}