package proyecto2025.charruabus.Publisher;

import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import proyecto2025.charruabus.Dto.Notificacion.NotificacionDto;

@Component
@RequiredArgsConstructor
public class NotificacionPublisher {
    private final ApplicationEventPublisher publisher;

    @Async("taskExecutor")
    public void publish(Long clienteId, String titulo, String mensaje) {
        NotificacionDto notificacion = NotificacionDto.builder()
                .titulo(titulo)
                .mensaje(mensaje)
                .clienteId(clienteId)
                .build();

        publisher.publishEvent(notificacion);
    }
}