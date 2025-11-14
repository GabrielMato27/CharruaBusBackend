package proyecto2025.charruabus.Dto.Notificacion;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import proyecto2025.charruabus.Type.TipoNotificacion;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class NotificacionUsuarioDto {
    private Long id;
    private Long compraId;
    private String titulo;
    private String mensaje;
    private LocalDateTime fecha;
    private Long timestamp;
    private boolean leido;
    private TipoNotificacion tipo;
}
