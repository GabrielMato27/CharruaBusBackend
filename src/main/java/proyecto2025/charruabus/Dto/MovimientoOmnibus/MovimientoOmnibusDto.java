package proyecto2025.charruabus.Dto.MovimientoOmnibus;

import lombok.Builder;
import lombok.Data;
import proyecto2025.charruabus.Type.TipoMovimientoOmnibus;

import java.time.LocalDateTime;

@Data
@Builder
public class MovimientoOmnibusDto {
    private Long id;
    private Long omnibusId;
    private String origen;
    private String destino;
    private Long origenId;
    private Long destinoId;
    private LocalDateTime fechaHoraSalida;
    private LocalDateTime fechaHoraLlegada;
    private TipoMovimientoOmnibus tipoMovimientoOmnibus;
    private Long viajeId;
    private Long mantenimientoId;
}
