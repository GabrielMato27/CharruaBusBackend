package proyecto2025.charruabus.Controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import proyecto2025.charruabus.Dto.Notificacion.NotificacionDto;
import proyecto2025.charruabus.Dto.Notificacion.NotificacionUsuarioDto;
import proyecto2025.charruabus.Response.ApiResponse;
import proyecto2025.charruabus.Service.NotificacionUsuarioService;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Sinks;

@Tag(
        name = "Notificaciones",
        description = "Operaciones para listar y marcar notificaciones de un cliente"
)
@RestController
@RequestMapping("/notificaciones")
@RequiredArgsConstructor
public class NotificacionController {
    private final NotificacionUsuarioService service;

    private final Sinks.Many<NotificacionDto> sink = Sinks.many().multicast().directBestEffort();

    @Operation(
            summary = "Listar notificaciones",
            description = "Devuelve todas las notificaciones de un cliente, paginadas y ordenadas primero por estado de lectura (no leídas primero) y luego por fecha descendente"
    )
    @GetMapping("/all")
    public ResponseEntity<Page<NotificacionUsuarioDto>> listar(
            @RequestParam Long clienteId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @AuthenticationPrincipal(expression="username") String actorUsername
    ) throws AccessDeniedException {
        Sort sort = Sort.by(Sort.Order.desc("fecha"));
        Pageable pageable = PageRequest.of(page, size, sort);

        return ResponseEntity.ok(service.listar(clienteId, actorUsername, pageable));
    }

    @Operation(
            summary = "Marcar notificaciones como leídas",
            description = "Marca todas las notificaciones no leídas de un cliente como leídas"
    )
    @PatchMapping("/marcar-leidas")
    public ResponseEntity<ApiResponse<Void>> marcarLeidas(
            @RequestParam Long clienteId,
            @AuthenticationPrincipal(expression="username") String actorUsername
    ) throws AccessDeniedException {
        service.marcarLeidas(clienteId, actorUsername);
        ApiResponse<Void> response = new ApiResponse<>(null,
                "Notificaciones actualizadas correctamente.");
        return ResponseEntity.ok(response);
    }

    @Operation(
            summary = "Contar notificaciones no leídas",
            description = "Devuelve la cantidad de notificaciones que el cliente aún no ha leído"
    )
    @GetMapping("/pendientes/count")
    public ResponseEntity<ApiResponse<Long>> contarNoLeidas(
            @RequestParam Long clienteId,
            @AuthenticationPrincipal(expression="username") String actorUsername
    ) throws AccessDeniedException {
        long total = service.contarNoLeidas(clienteId, actorUsername);
        ApiResponse<Long> response = new ApiResponse<>(total,
                "Notificaciones contadas correctamente.");
        return ResponseEntity.ok(response);
    }

    @GetMapping(value="/stream", produces= MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<NotificacionDto> stream(@RequestParam Long clienteId) {
        return sink.asFlux()
                .filter(noti -> noti.getClienteId().equals(clienteId))
                .startWith(new NotificacionDto(clienteId,"Conectado","Recibiendo tus notificaciones"));
    }

    @EventListener
    public void onNotificacionEvento(NotificacionDto ev) {
        sink.tryEmitNext(ev);
    }
}