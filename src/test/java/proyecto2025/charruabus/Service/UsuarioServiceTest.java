package proyecto2025.charruabus.Service;

import com.opencsv.exceptions.CsvValidationException;
import jakarta.persistence.EntityNotFoundException;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import org.hibernate.validator.internal.engine.path.PathImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import proyecto2025.charruabus.Dto.Bulk.BulkLineResult;
import proyecto2025.charruabus.Dto.Bulk.BulkResponseDto;
import proyecto2025.charruabus.Dto.Estadisticas.EstadisticaUsuarioDto;
import proyecto2025.charruabus.Dto.Usuario.AltaUsuarioDto;
import proyecto2025.charruabus.Dto.Usuario.EditarUsuarioDto;
import proyecto2025.charruabus.Dto.Usuario.FiltroBusquedaUsuarioDto;
import proyecto2025.charruabus.Dto.Usuario.UsuarioDto;
import proyecto2025.charruabus.Exception.BusinessException;
import proyecto2025.charruabus.Exception.EmailAlreadyUsedException;
import proyecto2025.charruabus.Helper.UsuarioCsvRepresentation;
import proyecto2025.charruabus.Model.*;
import proyecto2025.charruabus.Repository.ClienteRepository;
import proyecto2025.charruabus.Repository.PasajeRepository;
import proyecto2025.charruabus.Repository.UsuarioRepository;
import proyecto2025.charruabus.Type.TipoCategoriaCliente;
import proyecto2025.charruabus.Type.TipoDocumento;
import proyecto2025.charruabus.Type.TipoRol;

import java.io.IOException;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UsuarioServiceTest {

    @Mock
    UsuarioRepository usuarioRepository;

    @Mock
    PasajeRepository pasajeRepository;

    @Mock
    ClienteRepository clienteRepository;

    @Mock
    PasswordEncoder passwordEncoder;

    @Mock
    Validator validator;

    @Mock
    AuthenticationService authenticationService;

    @InjectMocks
    @Spy
    UsuarioService service;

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
    void testBuscarUsuariosPorFiltro() {
        Usuario u1 = Administrador.builder().id(10L).email("a@x").build();
        Usuario u2 = Vendedor.builder().id(11L).email("b@x").build();
        Page<Usuario> pageIn = new PageImpl<>(List.of(u1, u2),
                PageRequest.of(0, 10), 2);
        when(usuarioRepository.filtrarUsuarios(any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(pageIn);

        Page<UsuarioDto> out = service.buscarUsuariosPorFiltro(
                FiltroBusquedaUsuarioDto.builder().build(),
                PageRequest.of(0, 10));

        assertThat(out.getTotalElements()).isEqualTo(2);
        assertThat(out.getContent())
                .extracting(UsuarioDto::getId)
                .containsExactly(10L, 11L);
    }

    @Test
    void testCrearUsuario() {
        AltaUsuarioDto dto = AltaUsuarioDto.builder()
                .email("nuevo@example.com")
                .password("p")
                .rol(TipoRol.VENDEDOR)
                .nombre("n")
                .apellido("a")
                .documento("123")
                .tipoDocumento(TipoDocumento.CEDULA)
                .fechaNacimiento(LocalDate.now().minusYears(20))
                .build();

        when(usuarioRepository.findByEmail("nuevo@example.com")).thenReturn(Optional.empty());
        when(passwordEncoder.encode("p")).thenReturn("ENC");
        when(usuarioRepository.save(any(Usuario.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        UsuarioDto out = service.crearUsuario(dto);

        assertThat(out.getEmail()).isEqualTo("nuevo@example.com");
        verify(usuarioRepository).save(argThat(u -> u.getPassword().equals("ENC") && u.getRol()==TipoRol.VENDEDOR));
    }

    @Test
    void testCrearUsuarioAdmin() {
        AltaUsuarioDto dto = AltaUsuarioDto.builder()
                .email("nuevoadm@example.com")
                .password("p")
                .rol(TipoRol.ADMIN)
                .nombre("n")
                .apellido("a")
                .documento("123")
                .tipoDocumento(TipoDocumento.CEDULA)
                .fechaNacimiento(LocalDate.now().minusYears(20))
                .build();

        when(usuarioRepository.findByEmail("nuevoadm@example.com")).thenReturn(Optional.empty());
        when(passwordEncoder.encode("p")).thenReturn("ENC");
        when(usuarioRepository.save(any(Usuario.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        UsuarioDto out = service.crearUsuario(dto);

        assertThat(out.getEmail()).isEqualTo("nuevoadm@example.com");
        verify(usuarioRepository).save(argThat(u -> u.getPassword().equals("ENC") && u.getRol()==TipoRol.ADMIN));
    }

    @Test
    void testCrearUsuarioEmailDuplicado() {
        when(usuarioRepository.findByEmail("dup@x.com")).thenReturn(Optional.of(vendedor));

        AltaUsuarioDto dto = AltaUsuarioDto.builder().email("dup@x.com").rol(TipoRol.VENDEDOR).build();
        assertThrows(EmailAlreadyUsedException.class, () -> service.crearUsuario(dto), "Email ya registrado en el sistema");
    }

    @Test
    void testCrearUsuarioFallaConRolCliente() {
        AltaUsuarioDto dto = AltaUsuarioDto.builder().email("c@x").rol(TipoRol.CLIENTE).build();
        assertThrows(IllegalArgumentException.class, () -> service.crearUsuario(dto), "Solo se permite crear VENDEDORES Y ADMINISTRADORES.");
    }

    @Test
    void testDesactivarUsuario() {
        Usuario u = Vendedor.builder().id(5L).activo(true).build();
        when(usuarioRepository.findById(5L)).thenReturn(Optional.of(u));

        doNothing().when(authenticationService).revokeAllUserTokens(u);

        service.toogleActivarUsuario(5L);

        assertThat(u.isActivo()).isFalse();
        verify(usuarioRepository).save(u);
    }

    @Test
    void testDesactivarUsuarioNoExistente() {
        when(usuarioRepository.findById(99L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.toogleActivarUsuario(99L))
                .isInstanceOf(EntityNotFoundException.class)
                .hasMessageContaining("Usuario no encontrado con id: 99");
    }

    @Test
    void testDesactivarUsuarioClienteConPasajesFuturos() {
        Cliente c = Cliente.builder().id(7L).rol(TipoRol.CLIENTE).activo(true).build();
        when(usuarioRepository.findById(7L)).thenReturn(Optional.of(c));
        when(pasajeRepository.findPasajesFuturosByCliente(eq(7L), any()))
                .thenReturn(List.of(new Pasaje()));

        assertThrows(BusinessException.class, () -> service.toogleActivarUsuario(7L), "No es posible desactivar: el usuario tiene pasajes futuros.");
    }

    @Test
    void testEditarUsuarioComoAdministrador() {
        EditarUsuarioDto dto = EditarUsuarioDto.builder()
                .nombre("Nombre2")
                .situacionLaboral(TipoCategoriaCliente.ESTUDIANTE)
                .apellido("")
                .build();
        cliente.setApellido("Apellido1");
        cliente.setNombre("Nombre1");

        when(usuarioRepository.findByEmailAndActivoTrue("adm@x.com"))
                .thenReturn(Optional.of(admin));
        when(usuarioRepository.findById(2L)).thenReturn(Optional.of(cliente));

        UsuarioDto out = service.editarUsuario(2L, "adm@x.com", dto);
        assertThat(out.getNombre()).isEqualTo("Nombre2");
        assertThat(out.getSituacionLaboral()).isEqualTo(TipoCategoriaCliente.ESTUDIANTE);
        assertThat(out.getApellido()).isEqualTo("Apellido1");
    }

    @Test
    void testEditarUsuario() {
        when(usuarioRepository.findByEmailAndActivoTrue("ven@x.com"))
                .thenReturn(Optional.of(vendedor));
        when(usuarioRepository.findById(2L)).thenReturn(Optional.of(vendedor));

        EditarUsuarioDto dto = EditarUsuarioDto.builder().apellido("ZZ").build();

        UsuarioDto out = service.editarUsuario(2L, "ven@x.com", dto);
        assertThat(out.getApellido()).isEqualTo("ZZ");
    }

    @Test
    void testEditarUsuarioAccesoDenegado() {
        when(usuarioRepository.findByEmailAndActivoTrue("ven@x.com"))
                .thenReturn(Optional.of(vendedor));

        assertThrows(AccessDeniedException.class,
                () -> service.editarUsuario(1L, "ven@x.com", new EditarUsuarioDto()), "No autorizado");
    }

    @Test
    void testEditarUsuarioActorNoExistente() {
        when(usuarioRepository.findByEmailAndActivoTrue("no@x")).thenReturn(Optional.empty());
        assertThrows(EntityNotFoundException.class,
                () -> service.editarUsuario(2L, "no@x", new EditarUsuarioDto()), "Usuario no encontrado: no@x");
    }

    @Test
    void testEditarUsuarioNoExistente() {
        when(usuarioRepository.findByEmailAndActivoTrue("adm@x.com"))
                .thenReturn(Optional.of(admin));

        when(usuarioRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(EntityNotFoundException.class,
                () -> service.editarUsuario(99L, "adm@x.com", new EditarUsuarioDto()), "Usuario no encontrado: 99");
    }

    @Test
    void testEditarUsuarioInactivo() {
        vendedor.setActivo(false);
        when(usuarioRepository.findByEmailAndActivoTrue("adm@x.com"))
                .thenReturn(Optional.of(admin));
        when(usuarioRepository.findById(2L)).thenReturn(Optional.of(vendedor));

        assertThrows(BusinessException.class,
                () -> service.editarUsuario(2L, "adm@x.com", new EditarUsuarioDto()), "Usuario Inactivo");
    }

    @Test
    void testObtenerUsuarioComoAdmin() {
        when(usuarioRepository.findByEmailAndActivoTrue("adm@x.com"))
                .thenReturn(Optional.of(admin));
        when(usuarioRepository.findById(3L)).thenReturn(Optional.of(cliente));
        UsuarioDto out = service.obtenerUsuario(3L, "adm@x.com");
        assertThat(out.getId()).isEqualTo(3L);
    }

    @Test
    void testObtenerUsuario() {
        when(usuarioRepository.findByEmailAndActivoTrue("cli@x.com"))
                .thenReturn(Optional.of(cliente));
        when(usuarioRepository.findById(3L)).thenReturn(Optional.of(cliente));
        UsuarioDto out = service.obtenerUsuario(3L, "cli@x.com");
        assertThat(out.getId()).isEqualTo(3L);
    }

    @Test
    void testObtenerUsuarioAccesoDenegado() {
        when(usuarioRepository.findByEmailAndActivoTrue("cli@x.com"))
                .thenReturn(Optional.of(cliente));
        assertThrows(AccessDeniedException.class,
                () -> service.obtenerUsuario(2L, "cli@x.com"));
    }

    @Test
    void testObtenerUsuarioActorNoExistente() {
        when(usuarioRepository.findByEmailAndActivoTrue("no@x")).thenReturn(Optional.empty());
        assertThrows(EntityNotFoundException.class,
                () -> service.obtenerUsuario(1L, "no@x"), "Usuario actor no encontrado: no@x");
    }

    @Test
    void testObtenerUsuarioNoExistente() {
        when(usuarioRepository.findByEmailAndActivoTrue("adm@x.com"))
                .thenReturn(Optional.of(admin));
        when(usuarioRepository.findById(77L)).thenReturn(Optional.empty());
        assertThrows(EntityNotFoundException.class,
                () -> service.obtenerUsuario(77L, "adm@x.com"), "Usuario actor no encontrado: 77");
    }

    @Test
    void testBuscarClientesPorTextoEmpty() {
        Page<UsuarioDto> p = service.buscarClientesPorTexto("   ", PageRequest.of(0,10));
        assertThat(p).isEmpty();
    }

    @Test
    void testBuscarClientesPorTextoWithMatches() {
        Usuario c = Cliente.builder().id(5L).email("c@x").build();
        when(usuarioRepository.buscarClientesPorTexto(eq("hola"), any()))
                .thenReturn(new PageImpl<>(List.of(c)));
        Page<UsuarioDto> out = service.buscarClientesPorTexto("hola", PageRequest.of(0,10));
        assertThat(out).hasSize(1).extracting(UsuarioDto::getId).containsExactly(5L);
    }

    @Test
    void testObtenerCantidadUsuariosPorTipoSoloRoles() {
        when(usuarioRepository.contarUsuariosPorRol()).thenReturn(List.of(
                new Object[]{ TipoRol.ADMIN, 2L },
                new Object[]{ TipoRol.VENDEDOR, 3L }
        ));
        when(clienteRepository.contarClientesPorCategoria()).thenReturn(List.of());

        List<EstadisticaUsuarioDto> out = service.obtenerCantidadUsuariosPorTipo();

        assertThat(out).hasSize(2);
        assertThat(out.get(0).getTipo()).isEqualTo("ADMIN");
        assertThat(out.get(0).getCantidad()).isEqualTo(2L);
        assertThat(out.get(1).getTipo()).isEqualTo("VENDEDOR");
        assertThat(out.get(1).getCantidad()).isEqualTo(3L);
    }

    @Test
    void testObtenerCantidadUsuariosPorTipoConClientes() {
        when(usuarioRepository.contarUsuariosPorRol()).thenReturn(List.of(
                new Object[]{ TipoRol.ADMIN, 1L },
                new Object[]{ TipoRol.VENDEDOR, 3L }
        ));

        when(clienteRepository.contarClientesPorCategoria()).thenReturn(List.of(
                new Object[]{ TipoCategoriaCliente.ESTUDIANTE, 5L },
                new Object[]{ TipoCategoriaCliente.JUBILADO, 2L }
        ));

        List<EstadisticaUsuarioDto> out = service.obtenerCantidadUsuariosPorTipo();

        assertThat(out).hasSize(4);

        assertThat(out.get(0))
                .extracting(EstadisticaUsuarioDto::getTipo, EstadisticaUsuarioDto::getCantidad)
                .containsExactly("ADMIN", 1L);

        assertThat(out.get(1))
                .extracting(EstadisticaUsuarioDto::getTipo, EstadisticaUsuarioDto::getCantidad)
                .containsExactly("VENDEDOR", 3L);

        assertThat(out.get(2))
                .extracting(EstadisticaUsuarioDto::getTipo, EstadisticaUsuarioDto::getCantidad)
                .containsExactly("CLIENTE_ESTUDIANTE", 5L);

        assertThat(out.get(3))
                .extracting(EstadisticaUsuarioDto::getTipo, EstadisticaUsuarioDto::getCantidad)
                .containsExactly("CLIENTE_JUBILADO", 2L);
    }

    @Test
    void testPageableOrderByTipoAscendente() {
        List<EstadisticaUsuarioDto> estadisticas = List.of(
                new EstadisticaUsuarioDto("A", 5),
                new EstadisticaUsuarioDto("C", 2),
                new EstadisticaUsuarioDto("B", 7),
                new EstadisticaUsuarioDto("D", 1)
        );

        doReturn(estadisticas).when(service).obtenerCantidadUsuariosPorTipo();

        Pageable pageRequest = PageRequest.of(0, 3);
        Page<EstadisticaUsuarioDto> page = service.obtenerCantidadUsuariosPorTipoPageable(
                "tipo", true, pageRequest
        );

        assertThat(page.getTotalElements()).isEqualTo(4);
        assertThat(page.getContent())
                .extracting(EstadisticaUsuarioDto::getTipo)
                .containsExactly("A", "B", "C");
    }

    @Test
    void testPageableOrderByTipoDescendente() {
        List<EstadisticaUsuarioDto> estadisticas = List.of(
                new EstadisticaUsuarioDto("A", 5),
                new EstadisticaUsuarioDto("C", 2),
                new EstadisticaUsuarioDto("B", 7),
                new EstadisticaUsuarioDto("D", 1)
        );

        doReturn(estadisticas).when(service).obtenerCantidadUsuariosPorTipo();

        Pageable pageRequest = PageRequest.of(0, 2);
        Page<EstadisticaUsuarioDto> page = service.obtenerCantidadUsuariosPorTipoPageable(
                "tipo", false, pageRequest
        );

        assertThat(page.getContent())
                .extracting(EstadisticaUsuarioDto::getTipo)
                .containsExactly("D", "C");
    }

    @Test
    void testPageableOrderByCantidadAscendente() {
        List<EstadisticaUsuarioDto> estadisticas = List.of(
                new EstadisticaUsuarioDto("A", 5),
                new EstadisticaUsuarioDto("C", 2),
                new EstadisticaUsuarioDto("B", 7),
                new EstadisticaUsuarioDto("D", 1)
        );

        doReturn(estadisticas).when(service).obtenerCantidadUsuariosPorTipo();

        Pageable page0 = PageRequest.of(0, 2);
        Page<EstadisticaUsuarioDto> first = service.obtenerCantidadUsuariosPorTipoPageable(
                "cantidad", true, page0
        );
        assertThat(first.getContent())
                .extracting(EstadisticaUsuarioDto::getCantidad)
                .containsExactly(1L, 2L);

        Pageable page1 = PageRequest.of(1, 2);
        Page<EstadisticaUsuarioDto> second = service.obtenerCantidadUsuariosPorTipoPageable(
                "cantidad", true, page1
        );
        assertThat(second.getContent())
                .extracting(EstadisticaUsuarioDto::getCantidad)
                .containsExactly(5L, 7L);
    }

    @Test
    void testPageableDefaultOrder() {
        List<EstadisticaUsuarioDto> estadisticas = List.of(
                new EstadisticaUsuarioDto("A", 5),
                new EstadisticaUsuarioDto("C", 2),
                new EstadisticaUsuarioDto("B", 7),
                new EstadisticaUsuarioDto("D", 1)
        );

        doReturn(estadisticas).when(service).obtenerCantidadUsuariosPorTipo();

        Pageable pageRequest = PageRequest.of(0, 4);
        Page<EstadisticaUsuarioDto> page = service.obtenerCantidadUsuariosPorTipoPageable(
                "noExiste", true, pageRequest
        );

        assertThat(page.getContent())
                .extracting(EstadisticaUsuarioDto::getTipo)
                .containsExactly("A", "B", "C", "D");
    }

    @Test
    void testImportarUsuariosCabecerasFaltantes() throws CsvValidationException, IOException {
        String csv = "email,password,nombre\n" +
                "foo@a.com,pass,Juan Pérez\n";

        MockMultipartFile file = new MockMultipartFile(
                "file", "test.csv", "text/csv", csv.getBytes()
        );

        BulkResponseDto resp = service.importarUsuarios(file);

        assertEquals(1, resp.getResults().size());
        BulkLineResult resultado = resp.getResults().get(0);
        assertFalse(resultado.isCreado());
        assertTrue(resultado.getMensaje().contains("encabezados obligatorios"));
    }

    @Test
    void testImportarUsuarios() throws Exception {
        String csv =
                "email,password,nombre,apellido,fechaNacimiento,documento,tipoDocumento,rol\n" +
                        "a@a.com,12345678,Juan,Pérez,1990-05-12,12345678,PASAPORTE,ADMIN\n" +
                        "b@b.com,87654321,Ana,Gómez,1985-03-20,87654321,CEDULA,VENDEDOR\n";
        MockMultipartFile file = new MockMultipartFile(
                "file", "ok.csv", "text/csv", csv.getBytes()
        );

        when(usuarioRepository.findByEmail("a@a.com")).thenReturn(Optional.empty());
        when(usuarioRepository.findByEmail("b@b.com")).thenReturn(Optional.empty());

        when(passwordEncoder.encode(anyString())).thenAnswer(inv -> "enc:" + inv.getArgument(0));

        BulkResponseDto resp = service.importarUsuarios(file);

        assertEquals(2, resp.getResults().size());
        assertTrue(resp.getResults().stream().allMatch(BulkLineResult::isCreado));

        verify(usuarioRepository).saveAll(captor.capture());
        List<Usuario> guardados = captor.getValue();
        assertEquals(2, guardados.size(), "Deberían guardarse exactamente 2 usuarios");
    }

    @Test
    void testImportarUsuariosEmailsDuplicadosDentroDelArchivo() throws Exception {
        String csv =
                "email,password,nombre,apellido,fechaNacimiento,documento,tipoDocumento,rol\n" +
                        "x@x.com,pass,Uno,Uno,1990-01-01,111,PASAPORTE,ADMIN\n" +
                        "x@x.com,pass,Dos,Dos,1992-02-02,222,CEDULA,VENDEDOR\n";

        MockMultipartFile file = new MockMultipartFile(
                "file", "dup.csv", "text/csv", csv.getBytes()
        );

        when(usuarioRepository.findByEmail("x@x.com")).thenReturn(Optional.empty());

        BulkResponseDto resp = service.importarUsuarios(file);

        assertEquals(2, resp.getResults().size());
        assertTrue(resp.getResults().get(0).isCreado());
        assertFalse(resp.getResults().get(1).isCreado());
        assertTrue(resp.getResults().get(1).getMensaje().contains("Email duplicado en el archivo"));
    }

    @Test
    void testImportarUsuariosEmailYaExistente() throws Exception {
        String csv =
                "email,password,nombre,apellido,fechaNacimiento,documento,tipoDocumento,rol\n" +
                        "z@z.com,pass,Tres,Tres,1991-03-03,333,PASAPORTE,ADMIN\n";
        MockMultipartFile file = new MockMultipartFile(
                "file", "existe.csv", "text/csv", csv.getBytes()
        );

        when(usuarioRepository.findByEmail("z@z.com")).thenReturn(Optional.of(new Vendedor()));

        BulkResponseDto resp = service.importarUsuarios(file);

        assertEquals(1, resp.getResults().size());
        BulkLineResult r = resp.getResults().get(0);
        assertFalse(r.isCreado());
        assertTrue(r.getMensaje().contains("ya registrado en el sistema"));
    }

    @Test
    void testImportarUsuariosValidacionFalla() throws Exception {
        String csv =
                "email,password,nombre,apellido,fechaNacimiento,documento,tipoDocumento,rol\n" +
                        "invalid,pass,Tres,Tres,1991-03-03,333,PASAPORTE,ADMIN\n";

        MockMultipartFile file = new MockMultipartFile(
                "file", "jsr.csv", "text/csv", csv.getBytes()
        );

        ConstraintViolation<UsuarioCsvRepresentation> vio = mock(ConstraintViolation.class);
        when(vio.getPropertyPath()).thenReturn(PathImpl.createPathFromString("email"));
        when(vio.getMessage()).thenReturn("El email es invalido");
        when(validator.validate(any(UsuarioCsvRepresentation.class)))
                .thenReturn(Set.of(vio));

        BulkResponseDto resp = service.importarUsuarios(file);

        assertEquals(1, resp.getResults().size());
        assertFalse(resp.getResults().get(0).isCreado());
        assertTrue(resp.getResults().get(0).getMensaje().contains("El email es invalido"));
    }

    @Test
    void testImportarUsuariosErrorDeTipo() throws Exception {
        String csv =
                "email,password,nombre,apellido,fechaNacimiento,documento,tipoDocumento,rol\n" +
                        "test@test.com,pass,Tres,Tres,invalidFecha,333,PASAPORTE,ADMIN\n";

        MockMultipartFile file = new MockMultipartFile(
                "file", "jsr.csv", "text/csv", csv.getBytes()
        );

        BulkResponseDto resp = service.importarUsuarios(file);

        assertEquals(1, resp.getResults().size());
        assertFalse(resp.getResults().get(0).isCreado());
        assertTrue(resp.getResults().get(0).getMensaje().contains("Error de tipo"));
    }

    @Test
    void testImportarUsuariosRolInvalido() throws Exception {
        String csv =
                "email,password,nombre,apellido,fechaNacimiento,documento,tipoDocumento,rol\n" +
                        "a@a.com,12345678,Juan,Pérez,1990-05-12,12345678,PASAPORTE,INVALID\n" +
                        "b@b.com,87654321,Ana,Gómez,1985-03-20,87654321,CEDULA,INVALID\n";
        MockMultipartFile file = new MockMultipartFile(
                "file", "ok.csv", "text/csv", csv.getBytes()
        );

        when(usuarioRepository.findByEmail("a@a.com")).thenReturn(Optional.empty());
        when(usuarioRepository.findByEmail("b@b.com")).thenReturn(Optional.empty());

        BulkResponseDto resp = service.importarUsuarios(file);

        assertEquals(2, resp.getResults().size());
        assertFalse(resp.getResults().get(0).isCreado());
        assertFalse(resp.getResults().get(1).isCreado());
        assertTrue(resp.getResults().get(0).getMensaje().contains("Rol inválido en CSV"));
        assertTrue(resp.getResults().get(1).getMensaje().contains("Rol inválido en CSV"));
    }

    @Test
    void testImportarUsuariosTipoDocumentoInvalido() throws Exception {
        String csv =
                "email,password,nombre,apellido,fechaNacimiento,documento,tipoDocumento,rol\n" +
                        "a@a.com,12345678,Juan,Pérez,1990-05-12,12345678,INVALID,ADMIN\n" +
                        "b@b.com,87654321,Ana,Gómez,1985-03-20,87654321,INVALID,ADMIN\n";
        MockMultipartFile file = new MockMultipartFile(
                "file", "ok.csv", "text/csv", csv.getBytes()
        );

        when(usuarioRepository.findByEmail("a@a.com")).thenReturn(Optional.empty());
        when(usuarioRepository.findByEmail("b@b.com")).thenReturn(Optional.empty());

        BulkResponseDto resp = service.importarUsuarios(file);

        assertEquals(2, resp.getResults().size());
        assertFalse(resp.getResults().get(0).isCreado());
        assertFalse(resp.getResults().get(1).isCreado());
        assertTrue(resp.getResults().get(0).getMensaje().contains("TipoDocumento inválido en CSV"));
        assertTrue(resp.getResults().get(1).getMensaje().contains("TipoDocumento inválido en CSV"));
    }

    @Test
    void testImportarUsuariosCliente() throws Exception {
        String csv =
                "email,password,nombre,apellido,fechaNacimiento,documento,tipoDocumento,rol\n" +
                        "a@a.com,12345678,Juan,Pérez,1990-05-12,12345678,PASAPORTE,CLIENTE\n" +
                        "b@b.com,87654321,Ana,Gómez,1985-03-20,87654321,CEDULA,VENDEDOR\n";
        MockMultipartFile file = new MockMultipartFile(
                "file", "ok.csv", "text/csv", csv.getBytes()
        );

        when(usuarioRepository.findByEmail("a@a.com")).thenReturn(Optional.empty());
        when(usuarioRepository.findByEmail("b@b.com")).thenReturn(Optional.empty());

        when(passwordEncoder.encode(anyString())).thenAnswer(inv -> "enc:" + inv.getArgument(0));

        BulkResponseDto resp = service.importarUsuarios(file);

        assertEquals(2, resp.getResults().size());
        assertFalse(resp.getResults().get(0).isCreado());
        assertTrue(resp.getResults().get(1).isCreado());
        assertTrue(resp.getResults().get(0).getMensaje().contains("No puedes importar CLIENTES vía este CSV"));
        assertTrue(resp.getResults().get(1).getMensaje().contains("OK"));
    }
}
