package proyecto2025.charruabus.Service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import proyecto2025.charruabus.Model.Administrador;
import proyecto2025.charruabus.Model.Cliente;
import proyecto2025.charruabus.Model.Usuario;
import proyecto2025.charruabus.Model.Vendedor;
import proyecto2025.charruabus.Repository.UsuarioRepository;
import proyecto2025.charruabus.Type.TipoRol;

import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UsuarioDetailsServiceTest {

    @Mock
    UsuarioRepository usuarioRepository;

    @InjectMocks
    @Spy
    UsuarioDetailsService service;

    @Captor
    ArgumentCaptor<List<Usuario>> captor;

    Usuario admin;
    Usuario vendedor;
    Usuario cliente;

    @BeforeEach
    void setUp() {
        admin = Administrador.builder().id(1L).email("adm@x.com").rol(TipoRol.ADMIN).activo(true).build();
        vendedor = Vendedor.builder().id(2L).email("ven@x.com").rol(TipoRol.VENDEDOR).activo(true).build();
        cliente = Cliente.builder().id(3L).email("cli@x.com").rol(TipoRol.CLIENTE).activo(true).build();
    }

    @Test
    void testLoadUserByUsername() {
        String email = "test@correo.com";
        Usuario userMock = mock(Usuario.class, withSettings().extraInterfaces(UserDetails.class));
        when(((UserDetails) userMock).getUsername()).thenReturn(email);
        when(usuarioRepository.findByEmail(email)).thenReturn(Optional.of(userMock));

        UserDetails ud = service.loadUserByUsername(email);

        assertNotNull(ud);
        assertEquals(email, ud.getUsername());
        verify(usuarioRepository).findByEmail(email);
    }

    @Test
    void testLoadUserByUsernameUsuarioNoExiste() {
        String email = "no@existe.com";
        when(usuarioRepository.findByEmail(email)).thenReturn(Optional.empty());

        assertThrows(UsernameNotFoundException.class, () ->
                service.loadUserByUsername(email),
                "No existe usuario registrado para el email: " + email
        );
        verify(usuarioRepository).findByEmail(email);
    }

    @Test
    void testGetUsuario() {
        Long id = 1L;
        Usuario u = new Administrador();
        when(usuarioRepository.findById(id)).thenReturn(Optional.of(u));

        Usuario res = service.getUsuario(id);

        assertSame(u, res);
        verify(usuarioRepository).findById(id);
    }

    @Test
    void testGetUsuarioNoExistente() {
        Long id = 99L;
        when(usuarioRepository.findById(id)).thenReturn(Optional.empty());

        assertThrows(NoSuchElementException.class, () ->
                service.getUsuario(id)
        );
        verify(usuarioRepository).findById(id);
    }
}
