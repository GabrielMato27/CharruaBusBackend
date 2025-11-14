package proyecto2025.charruabus.Dto.Pasaje;

import jakarta.validation.constraints.AssertTrue;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;
import proyecto2025.charruabus.Type.TipoEstadoPasaje;

import java.time.LocalDate;
import java.util.List;

@Data
public class FiltroBusquedaPasajeDto {
    private List<TipoEstadoPasaje> estados;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDate fechaDesde;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDate fechaHasta;

    private Long origenId;

    private Long destinoId;

    @AssertTrue(message = "La fecha de llegada debe ser posterior a la fecha de salida")
    private boolean isFechasValidas() {
        if (fechaDesde == null || fechaHasta == null) {
            return true;
        }
        return fechaHasta.isAfter(fechaDesde);
    }
}
