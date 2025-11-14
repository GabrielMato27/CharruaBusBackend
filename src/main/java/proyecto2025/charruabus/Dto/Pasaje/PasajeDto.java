package proyecto2025.charruabus.Dto.Pasaje;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import proyecto2025.charruabus.Type.TipoEstadoPasaje;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Builder
@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class PasajeDto {
    private Long id;
    private Long compraId;
    private LocalDateTime fecha;
    private LocalDateTime fechaLlegada;
    private LocalDateTime fechaCompra;
    private Integer numeroAsiento;
    private String paradaOrigen;
    private String paradaDestino;
    private Long paradaOrigenId;
    private Long paradaDestinoId;
    private BigDecimal precio;
    private BigDecimal descuento;
    private BigDecimal subtotal;
    TipoEstadoPasaje estadoPasaje;
    private LocalDateTime fechaDevolucion;
    private BigDecimal montoReintegrado;
    private boolean fueReembolsado;
}
