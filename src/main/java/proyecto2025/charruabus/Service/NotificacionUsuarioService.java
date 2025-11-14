package proyecto2025.charruabus.Service;

import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import proyecto2025.charruabus.Dto.Notificacion.NotificacionUsuarioDto;
import proyecto2025.charruabus.Model.Cliente;
import proyecto2025.charruabus.Model.NotificacionUsuario;
import proyecto2025.charruabus.Model.Usuario;
import proyecto2025.charruabus.Repository.NotificacionUsuarioRepository;
import proyecto2025.charruabus.Repository.UsuarioRepository;
import proyecto2025.charruabus.Type.TipoNotificacion;
import proyecto2025.charruabus.Type.TipoRol;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class NotificacionUsuarioService {
    private final NotificacionUsuarioRepository repository;
    private final UsuarioRepository usuarioRepository;

    public Page<NotificacionUsuarioDto> listar(Long clienteId, String actorUsername, Pageable pageable) throws AccessDeniedException {
        Usuario actor = usuarioRepository
                .findByEmailAndActivoTrue(actorUsername)
                .orElseThrow(() ->
                        new EntityNotFoundException("Usuario actor no encontrado: " + actorUsername)
                );

        // Si es cliente, solo el mismo usuario puede ver su información
        if (actor.getRol() == TipoRol.CLIENTE && !actor.getId().equals(clienteId)) {
            throw new AccessDeniedException("No autorizado");
        }

        Page<NotificacionUsuario> pagina = repository.findByClienteId(clienteId, pageable);

        return pagina.map(DtoService::notificacionUsuarioDto);
    }

    public void marcarLeidas(Long clienteId, String actorUsername) throws AccessDeniedException {
        Usuario actor = usuarioRepository
                .findByEmailAndActivoTrue(actorUsername)
                .orElseThrow(() ->
                        new EntityNotFoundException("Usuario actor no encontrado: " + actorUsername)
                );

        // Si es cliente, solo el mismo usuario puede ver su información
        if (actor.getRol() == TipoRol.CLIENTE && !actor.getId().equals(clienteId)) {
            throw new AccessDeniedException("No autorizado");
        }

        List<NotificacionUsuario> todas = repository.findByClienteIdAndLeidoFalse(clienteId);
        todas.forEach(n -> n.setLeido(true));
        repository.saveAll(todas);
    }

    public long contarNoLeidas(Long clienteId, String actorUsername) throws AccessDeniedException {
        Usuario actor = usuarioRepository
                .findByEmailAndActivoTrue(actorUsername)
                .orElseThrow(() ->
                        new EntityNotFoundException("Usuario actor no encontrado: " + actorUsername)
                );

        // Si es cliente, solo el mismo usuario puede ver su información
        if (actor.getRol() == TipoRol.CLIENTE && !actor.getId().equals(clienteId)) {
            throw new AccessDeniedException("No autorizado");
        }

        return repository.countByClienteIdAndLeidoFalse(clienteId);
    }

    public void guardar(Cliente cliente,
                        Long compraId,
                        String titulo,
                        String mensaje,
                        TipoNotificacion tipo) {
        NotificacionUsuario notificacionUsuario = NotificacionUsuario.builder()
                .cliente(cliente)
                .compraId(compraId)
                .titulo(titulo)
                .mensaje(mensaje)
                .tipo(tipo)
                .build();
        repository.save(notificacionUsuario);
    }
}
