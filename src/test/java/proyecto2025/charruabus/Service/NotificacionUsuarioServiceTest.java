package proyecto2025.charruabus.Service;

import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import proyecto2025.charruabus.Dto.Notificacion.NotificacionUsuarioDto;
import proyecto2025.charruabus.Model.Administrador;
import proyecto2025.charruabus.Model.Cliente;
import proyecto2025.charruabus.Model.NotificacionUsuario;
import proyecto2025.charruabus.Model.Usuario;
import proyecto2025.charruabus.Repository.NotificacionUsuarioRepository;
import proyecto2025.charruabus.Repository.UsuarioRepository;
import proyecto2025.charruabus.Type.TipoNotificacion;
import proyecto2025.charruabus.Type.TipoRol;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class NotificacionUsuarioServiceTest {

    @Mock
    NotificacionUsuarioRepository notificacionUsuarioRepository;

    @Mock
    UsuarioRepository usuarioRepository;

    @InjectMocks
    NotificacionUsuarioService service;

    Usuario admin;
    Usuario clienteUsuario;
    Cliente clienteModel;
    NotificacionUsuario notif1;

    @BeforeEach
    void setup() {
        MockitoAnnotations.openMocks(this);

        admin = new Administrador();
        admin.setId(1L);
        admin.setEmail("admin@x.com");
        admin.setRol(TipoRol.ADMIN);
        admin.setActivo(true);

        clienteUsuario = new Cliente();
        clienteUsuario.setId(2L);
        clienteUsuario.setEmail("cli@x.com");
        clienteUsuario.setRol(TipoRol.CLIENTE);
        clienteUsuario.setActivo(true);

        notif1 = NotificacionUsuario.builder()
                .id(42L)
                .cliente(clienteModel)
                .leido(false)
                .titulo("T1")
                .mensaje("M1")
                .tipo(TipoNotificacion.COMPRA)
                .build();
    }

    @Test
    void testListarActorNoExiste() {
        when(usuarioRepository.findByEmailAndActivoTrue("foo")).thenReturn(Optional.empty());

        EntityNotFoundException ex = assertThrows(EntityNotFoundException.class,
                () -> service.listar(2L, "foo", PageRequest.of(0,10)));
        assertTrue(ex.getMessage().contains("Usuario actor no encontrado"));
    }

    @Test
    void testListarClienteDistintoAccesoDenegado() {
        when(usuarioRepository.findByEmailAndActivoTrue("cli@x.com"))
                .thenReturn(Optional.of(clienteUsuario));

        AccessDeniedException ex = assertThrows(AccessDeniedException.class,
                () -> service.listar(999L, "cli@x.com", PageRequest.of(0,10)));
        assertEquals("No autorizado", ex.getMessage());
    }

    @Test
    void testListarAdmin() throws Exception {
        Page<NotificacionUsuario> pageIn = new PageImpl<>(List.of(notif1));
        when(usuarioRepository.findByEmailAndActivoTrue("admin@x.com"))
                .thenReturn(Optional.of(admin));
        when(notificacionUsuarioRepository.findByClienteId(2L, PageRequest.of(0,10)))
                .thenReturn(pageIn);

        Page<NotificacionUsuarioDto> result = service.listar(2L, "admin@x.com", PageRequest.of(0,10));

        assertEquals(1, result.getTotalElements());
        NotificacionUsuarioDto dto = result.getContent().get(0);
        assertEquals("T1", dto.getTitulo());
        assertEquals("M1", dto.getMensaje());
        assertEquals(TipoNotificacion.COMPRA, dto.getTipo());
    }

    @Test
    void testMarcarLeidasActorNoExiste() {
        when(usuarioRepository.findByEmailAndActivoTrue("foo")).thenReturn(Optional.empty());

        EntityNotFoundException ex = assertThrows(EntityNotFoundException.class,
                () -> service.marcarLeidas(2L, "foo"));
        assertTrue(ex.getMessage().contains("Usuario actor no encontrado"));
    }

    @Test
    void testMarcarLeidasClienteDistintoAccesoDenegado() {
        when(usuarioRepository.findByEmailAndActivoTrue("cli@x.com"))
                .thenReturn(Optional.of(clienteUsuario));

        AccessDeniedException ex = assertThrows(AccessDeniedException.class,
                () -> service.marcarLeidas(999L, "cli@x.com"));
        assertEquals("No autorizado", ex.getMessage());
    }

    @Test
    void testMarcarLeidas() throws Exception {
        when(usuarioRepository.findByEmailAndActivoTrue("admin@x.com"))
                .thenReturn(Optional.of(admin));
        when(notificacionUsuarioRepository.findByClienteIdAndLeidoFalse(2L))
                .thenReturn(List.of(notif1));

        service.marcarLeidas(2L, "admin@x.com");

        assertTrue(notif1.isLeido());
        verify(notificacionUsuarioRepository).saveAll(List.of(notif1));
    }

    @Test
    void testContarNoLeidasActorNoExiste() {
        when(usuarioRepository.findByEmailAndActivoTrue("foo")).thenReturn(Optional.empty());

        EntityNotFoundException ex = assertThrows(EntityNotFoundException.class,
                () -> service.contarNoLeidas(2L, "foo"));
        assertTrue(ex.getMessage().contains("Usuario actor no encontrado"));
    }

    @Test
    void testContarNoLeidasClienteDistintoAccesoDenegado() {
        when(usuarioRepository.findByEmailAndActivoTrue("cli@x.com"))
                .thenReturn(Optional.of(clienteUsuario));

        AccessDeniedException ex = assertThrows(AccessDeniedException.class,
                () -> service.contarNoLeidas(999L, "cli@x.com"));
        assertEquals("No autorizado", ex.getMessage());
    }

    @Test
    void testContarNoLeidas() throws Exception {
        when(usuarioRepository.findByEmailAndActivoTrue("admin@x.com"))
                .thenReturn(Optional.of(admin));
        when(notificacionUsuarioRepository.countByClienteIdAndLeidoFalse(2L)).thenReturn(5L);

        long c = service.contarNoLeidas(2L, "admin@x.com");
        assertEquals(5L, c);
    }

    @Test
    void testGuardar() {
        service.guardar(clienteModel, 77L, "TITULO", "MSG", TipoNotificacion.CIERRE_VENTA);

        ArgumentCaptor<NotificacionUsuario> cap = ArgumentCaptor.forClass(NotificacionUsuario.class);
        verify(notificacionUsuarioRepository).save(cap.capture());
        NotificacionUsuario saved = cap.getValue();

        assertEquals(clienteModel, saved.getCliente());
        assertEquals(77L, saved.getCompraId());
        assertEquals("TITULO", saved.getTitulo());
        assertEquals("MSG", saved.getMensaje());
        assertEquals(TipoNotificacion.CIERRE_VENTA, saved.getTipo());
    }
}
