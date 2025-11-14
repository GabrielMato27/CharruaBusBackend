package proyecto2025.charruabus.Dto.Compra;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import proyecto2025.charruabus.Dto.Pasaje.PasajeDto;
import proyecto2025.charruabus.Type.TipoEstadoCompra;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Builder
@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class DetalleCompraDto {
    private Long id;
    private LocalDateTime fechaCompra;
    private BigDecimal precioActual;
    private BigDecimal precioOriginal;
    private Long vendedorId;
    private Long clienteId;
    private int cantidadPasajes;
    private TipoEstadoCompra estado;
    private List<PasajeDto> pasajes;
}
