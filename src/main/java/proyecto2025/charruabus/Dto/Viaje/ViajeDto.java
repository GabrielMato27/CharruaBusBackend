package proyecto2025.charruabus.Dto.Viaje;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@AllArgsConstructor
public class ViajeDto {
    private Long id;
    private Long omnibusId;
    private LocalDateTime fechaHoraSalida;
    private LocalDateTime fechaHoraLlegada;
    private String nombreLocalidadOrigen;
    private String nombreLocalidadDestino;
    private int cantidadPasajesVendibles;
    private int asientosDisponibles;
    private boolean ventaDisponible;
    private BigDecimal precioPorTramo;
    private BigDecimal precioTotal;
}
