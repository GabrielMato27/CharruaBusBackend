package proyecto2025.charruabus.Dto.Viaje;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;
import java.time.LocalDateTime;

@AllArgsConstructor
@NoArgsConstructor
@Data
public class FiltroBusquedaViajeDisponibleDto {
    @NotNull(message = "La localidad de origen es obligatoria")
    private Long idLocalidadOrigen;
    @NotNull(message = "La localidad de destino es obligatoria")
    private Long idLocalidadDestino;
    @NotNull(message = "Una fecha de viaje debe ser indicada")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDate fechaViaje;
    @Min(value = 1, message = "Al menos un pasaje debe ser ingresado")
    private int cantidadPasajes;
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDateTime fechaHoraDesde;
}