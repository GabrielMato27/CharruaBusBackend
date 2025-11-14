package proyecto2025.charruabus.Dto.Notificacion;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class NotificacionDto {
    private Long clienteId;
    private String titulo;
    private String mensaje;
}