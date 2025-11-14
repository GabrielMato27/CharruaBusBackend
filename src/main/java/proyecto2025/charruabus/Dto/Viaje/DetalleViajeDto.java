package proyecto2025.charruabus.Dto.Viaje;

import lombok.Builder;
import lombok.Data;
import proyecto2025.charruabus.Dto.Asiento.AsientoDto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
public class DetalleViajeDto {
    private Long id;
    private Long omnibusId;
    private String omnibusMatricula;
    private LocalDateTime fechaHoraSalida;
    private LocalDateTime fechaHoraLlegada;
    private BigDecimal precio;
    private String nombreLocalidadOrigen;
    private String nombreLocalidadDestino;
    private Long localidadOrigenId;
    private Long localidadDestinoId;
    private int cantidadPasajesVendibles;
    private int cantidadAsientosVendidos;
    private int cantidadAsientosDisponibles;
    private int cantidadAsientosReservados;
    private boolean ventaDisponible;
    private BigDecimal precioPorTramo;
    private List<ParadaProgramadaDto> paradas;
    private List<AsientoDto> asientos;
}