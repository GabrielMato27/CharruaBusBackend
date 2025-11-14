package proyecto2025.charruabus.Dto.Pasaje;

import jakarta.validation.constraints.AssertTrue;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;
import proyecto2025.charruabus.Type.TipoEstadoPasaje;

import java.time.LocalDateTime;
import java.util.List;

@Data
public class FiltroPasajeViajeDto {
    private int numeroAsiento;

    private List<TipoEstadoPasaje> estados;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDateTime fechaDesde;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDateTime fechaHasta;

    private Long origenId;

    private Long destinoId;

    @AssertTrue(message = "La fecha de llegada debe ser posterior a la fecha de salida")
    private boolean isFechasValidas() {
        if (fechaDesde == null || fechaHasta == null) {
            return true;
        }
        return !fechaHasta.isBefore(fechaDesde);
    }
}
