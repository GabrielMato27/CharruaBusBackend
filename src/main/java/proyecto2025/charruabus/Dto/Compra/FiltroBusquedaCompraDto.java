package proyecto2025.charruabus.Dto.Compra;

import jakarta.validation.constraints.AssertTrue;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;
import proyecto2025.charruabus.Type.TipoEstadoCompra;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Data
public class FiltroBusquedaCompraDto {
    private List<TipoEstadoCompra> estados;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDate fechaDesde;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDate fechaHasta;

    private BigDecimal montoMin;

    private BigDecimal montoMax;

    @AssertTrue(message = "La fecha de llegada debe ser posterior a la fecha de salida")
    private boolean isFechasValidas() {
        if (fechaDesde == null || fechaHasta == null) {
            return true;
        }
        return !fechaHasta.isBefore(fechaDesde);
    }
}
