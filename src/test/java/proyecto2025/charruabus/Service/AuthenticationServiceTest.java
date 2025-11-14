package proyecto2025.charruabus.Service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.InternalAuthenticationServiceException;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import proyecto2025.charruabus.Dto.Auth.*;
import proyecto2025.charruabus.Dto.Usuario.RegistrarClienteDto;
import proyecto2025.charruabus.Exception.BadCredentialsException;
import proyecto2025.charruabus.Exception.BusinessException;
import proyecto2025.charruabus.Exception.EmailAlreadyUsedException;
import proyecto2025.charruabus.Exception.EmailNotVerifiedException;
import proyecto2025.charruabus.Model.*;
import proyecto2025.charruabus.Repository.TokenMobileAppRepository;
import proyecto2025.charruabus.Repository.TokenRepository;
import proyecto2025.charruabus.Repository.UsuarioRepository;
import proyecto2025.charruabus.Repository.VerificationTokenRepository;
import proyecto2025.charruabus.Type.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthenticationServiceTest {

    @InjectMocks
    private AuthenticationService authenticationService;
    @Mock
    private UsuarioRepository usuarioRepository;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private JwtService jwtService;
    @Mock
    private AuthenticationManager authenticationManager;
    @Mock
    private TokenRepository tokenRepository;
    @Mock
    private TokenMobileAppRepository tokenMobileAppRepository;
    @Mock
    private VerificationTokenRepository verificationTokenRepository;
    @Mock
    private NotificacionService notificacionService;

    private RegistrarClienteDto registrarDto;

    @BeforeEach
    void setUp() {
        registrarDto = new RegistrarClienteDto();
        registrarDto.setEmail("cliente@test.com");
        registrarDto.setPassword("123456Aa");
        registrarDto.setNombre("Carlos");
        registrarDto.setApellido("Gómez");
        registrarDto.setTipoDocumento(TipoDocumento.CEDULA);
        registrarDto.setDocumento("12345678");
        registrarDto.setFechaNacimiento(java.time.LocalDate.of(1990, 1, 1));
        registrarDto.setSituacionLaboral(TipoCategoriaCliente.ESTUDIANTE);
    }

    @Test
    void testRegistrarClienteConEmailYaExistente() {
        when(usuarioRepository.findByEmail(registrarDto.getEmail()))
                .thenReturn(Optional.of(new Cliente()));

        assertThrows(EmailAlreadyUsedException.class, () -> authenticationService.registrarCliente(registrarDto));
        verify(usuarioRepository, never()).save(any());
    }

    @Test
    void testRegistrarClienteExitosamente() {
        when(usuarioRepository.findByEmail(registrarDto.getEmail()))
                .thenReturn(Optional.empty());

        when(usuarioRepository.save(any(Cliente.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        authenticationService.registrarCliente(registrarDto);

        verify(usuarioRepository).save(any(Cliente.class));
        verify(verificationTokenRepository).save(any(VerificationToken.class));
        verify(notificacionService).sendVerificationEmailAsync(any(Usuario.class), anyString());
    }

    @Test
    void testLoginConCredencialesInvalidas() {
        LoginRequestDto request = new LoginRequestDto("user@test.com", "wrongpass");

        doThrow(new InternalAuthenticationServiceException("Credenciales erróneas"))
                .when(authenticationManager)
                .authenticate(any());

        assertThrows(BadCredentialsException.class, () -> authenticationService.login(request));
    }

    @Test
    void testLoginConUsuarioNoVerificado() {
        LoginRequestDto request = new LoginRequestDto("noverificado@test.com", "password123");

        doThrow(new DisabledException("Debe verificar su cuenta"))
                .when(authenticationManager).authenticate(any());

        assertThrows(EmailNotVerifiedException.class, () -> authenticationService.login(request));
    }

    @Test
    void testLoginConUsuarioNoExistente() {
        LoginRequestDto request = new LoginRequestDto("inexistente@test.com", "password123");

        when(authenticationManager.authenticate(any())).thenReturn(null);
        when(usuarioRepository.findByEmailAndActivoTrue("inexistente@test.com")).thenReturn(Optional.empty());

        assertThrows(UsernameNotFoundException.class, () -> authenticationService.login(request));
    }

    @Test
    void testLoginRevocaTokensAnteriores() {
        LoginRequestDto request = new LoginRequestDto();
        request.setEmail("user@mail.com");
        request.setPassword("password123");

        Cliente usuario = new Cliente();
        usuario.setId(1L);
        usuario.setEmail("user@mail.com");
        usuario.setActivo(true);
        usuario.setEmailVerificado(true);

        Token token1 = new Token();
        token1.setRevocado(false);
        Token token2 = new Token();
        token2.setRevocado(false);

        when(authenticationManager.authenticate(any())).thenReturn(null);
        when(usuarioRepository.findByEmailAndActivoTrue("user@mail.com"))
                .thenReturn(Optional.of(usuario));
        when(tokenRepository.findAllValidTokenByUser(1L))
                .thenReturn(List.of(token1, token2));
        when(jwtService.generateToken(usuario, TipoDispositivo.WEB))
                .thenReturn("jwt-mock");

        authenticationService.login(request);

        assertTrue(token1.isRevocado());
        assertTrue(token2.isRevocado());
        verify(tokenRepository).saveAll(List.of(token1, token2));
    }

    @Test
    void testLoginExitosoDevuelveToken() {
        LoginRequestDto request = new LoginRequestDto("activo@test.com", "password123");

        Cliente usuario = new Cliente();
        usuario.setEmail("activo@test.com");
        usuario.setActivo(true);

        when(authenticationManager.authenticate(any())).thenReturn(null);
        when(usuarioRepository.findByEmailAndActivoTrue("activo@test.com")).thenReturn(Optional.of(usuario));
        when(jwtService.generateToken(usuario, TipoDispositivo.WEB)).thenReturn("jwt-mock");

        String token = authenticationService.login(request);

        assertEquals("jwt-mock", token);
        verify(jwtService).generateToken(usuario, TipoDispositivo.WEB);
    }

    @Test
    void testLoginMobileConCredencialesInvalidas() {
        LoginRequestMobileDto request = new LoginRequestMobileDto();
        request.setEmail("user@test.com");
        request.setPassword("wrongpass");
        request.setDeviceToken("device123");

        doThrow(new InternalAuthenticationServiceException("Credenciales erróneas"))
                .when(authenticationManager).authenticate(any());

        assertThrows(BadCredentialsException.class, () -> authenticationService.loginMobile(request));
    }

    @Test
    void testLoginMobileConUsuarioNoVerificado() {
        LoginRequestMobileDto request = new LoginRequestMobileDto();
        request.setEmail("noverificado@test.com");
        request.setPassword("pass123");
        request.setDeviceToken("device123");

        doThrow(new DisabledException("No verificado"))
                .when(authenticationManager).authenticate(any());

        assertThrows(EmailNotVerifiedException.class, () -> authenticationService.loginMobile(request));
    }

    @Test
    void testLoginMobileConUsuarioNoExistente() {
        LoginRequestMobileDto request = new LoginRequestMobileDto();
        request.setEmail("inexistente@test.com");
        request.setPassword("pass123");
        request.setDeviceToken("device123");

        when(authenticationManager.authenticate(any())).thenReturn(null);
        when(usuarioRepository.findByEmailAndActivoTrue("inexistente@test.com")).thenReturn(Optional.empty());

        assertThrows(UsernameNotFoundException.class, () -> authenticationService.loginMobile(request));
    }

    @Test
    void testLoginMobileConRolDistintoDeCliente() {
        LoginRequestMobileDto request = new LoginRequestMobileDto();
        request.setEmail("admin@test.com");
        request.setPassword("pass123");
        request.setDeviceToken("device123");

        Usuario admin = mock(Usuario.class);
        when(admin.getRol()).thenReturn(TipoRol.ADMIN);

        when(authenticationManager.authenticate(any())).thenReturn(null);
        when(usuarioRepository.findByEmailAndActivoTrue("admin@test.com")).thenReturn(Optional.of(admin));

        assertThrows(IllegalArgumentException.class, () -> authenticationService.loginMobile(request));
    }

    @Test
    void testLoginMobileSinDeviceToken() {
        LoginRequestMobileDto request = new LoginRequestMobileDto();
        request.setEmail("cliente@test.com");
        request.setPassword("pass123");
        request.setDeviceToken("  ");

        Cliente cliente = new Cliente();
        cliente.setRol(TipoRol.CLIENTE);

        when(authenticationManager.authenticate(any())).thenReturn(null);
        when(usuarioRepository.findByEmailAndActivoTrue("cliente@test.com")).thenReturn(Optional.of(cliente));

        assertThrows(IllegalArgumentException.class, () -> authenticationService.loginMobile(request));
    }

    @Test
    void testLoginMobileConNuevoDeviceToken() {
        LoginRequestMobileDto request = new LoginRequestMobileDto();
        request.setEmail("nuevo@cliente.com");
        request.setPassword("pass123");
        request.setDeviceToken("nuevoDevice123");

        Cliente cliente = new Cliente();
        cliente.setId(1L);
        cliente.setRol(TipoRol.CLIENTE);
        cliente.setActivo(true);

        when(authenticationManager.authenticate(any())).thenReturn(null);
        when(usuarioRepository.findByEmailAndActivoTrue("nuevo@cliente.com")).thenReturn(Optional.of(cliente));
        when(tokenMobileAppRepository.findByDeviceToken("nuevoDevice123")).thenReturn(Optional.empty());
        when(jwtService.generateToken(cliente, TipoDispositivo.MOBILE)).thenReturn("jwt-nuevo");

        String token = authenticationService.loginMobile(request);

        assertEquals("jwt-nuevo", token);
        verify(tokenMobileAppRepository).save(any(TokenMobileApp.class));
    }

    @Test
    void testLoginMobileConTokenDeOtroCliente() {
        LoginRequestMobileDto request = new LoginRequestMobileDto();
        request.setEmail("cliente@test.com");
        request.setPassword("pass123");
        request.setDeviceToken("sharedDevice");

        Cliente actual = new Cliente();
        actual.setId(2L);
        actual.setRol(TipoRol.CLIENTE);
        actual.setActivo(true);

        Cliente otro = new Cliente();
        otro.setId(99L);

        TokenMobileApp tokenExistente = new TokenMobileApp();
        tokenExistente.setCliente(otro);

        when(authenticationManager.authenticate(any())).thenReturn(null);
        when(usuarioRepository.findByEmailAndActivoTrue("cliente@test.com")).thenReturn(Optional.of(actual));
        when(tokenMobileAppRepository.findByDeviceToken("sharedDevice")).thenReturn(Optional.of(tokenExistente));
        when(jwtService.generateToken(actual, TipoDispositivo.MOBILE)).thenReturn("jwt-correcto");

        String token = authenticationService.loginMobile(request);

        assertEquals("jwt-correcto", token);
        verify(tokenMobileAppRepository).save(argThat(t -> t.getCliente().getId().equals(2L)));
    }

    @Test
    void testVerifyEmailUsuarioNoEncontrado() {
        VerifyEmailRequestDto request = new VerifyEmailRequestDto();
        request.setEmail("desconocido@mail.com");
        request.setVerificationCode("abc123");

        when(usuarioRepository.findByEmail(request.getEmail()))
                .thenReturn(Optional.empty());

        assertThrows(UsernameNotFoundException.class, () -> authenticationService.verifyEmail(request));
    }

    @Test
    void testVerifyEmailTokenNoEncontrado() {
        VerifyEmailRequestDto request = new VerifyEmailRequestDto();
        request.setEmail("verificar@mail.com");
        request.setVerificationCode("invalid");

        Usuario user = new Cliente();
        user.setId(1L);
        user.setEmail("verificar@mail.com");
        user.setRol(TipoRol.CLIENTE);

        when(usuarioRepository.findByEmail(request.getEmail()))
                .thenReturn(Optional.of(user));
        when(verificationTokenRepository.findByUsuarioIdAndTokenAndTipo(
                1L, "invalid", TipoTokenVerificacion.EMAIL_VERIFICATION))
                .thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class, () -> authenticationService.verifyEmail(request));
    }

    @Test
    void testVerifyEmailTokenUsado() {
        VerifyEmailRequestDto request = new VerifyEmailRequestDto();
        request.setEmail("verificar@mail.com");
        request.setVerificationCode("abc123");

        Usuario user = new Cliente();
        user.setId(1L);
        user.setEmail("verificar@mail.com");
        user.setRol(TipoRol.CLIENTE);

        VerificationToken token = VerificationToken.builder()
                .token("abc123")
                .usado(true)
                .fechaExpiracion(LocalDateTime.now().plusHours(1))
                .build();

        when(usuarioRepository.findByEmail(request.getEmail()))
                .thenReturn(Optional.of(user));
        when(verificationTokenRepository.findByUsuarioIdAndTokenAndTipo(
                1L, "abc123", TipoTokenVerificacion.EMAIL_VERIFICATION))
                .thenReturn(Optional.of(token));

        assertThrows(IllegalArgumentException.class, () -> authenticationService.verifyEmail(request));
    }

    @Test
    void testVerifyEmailTokenExpirado() {
        VerifyEmailRequestDto request = new VerifyEmailRequestDto();
        request.setEmail("verificar@mail.com");
        request.setVerificationCode("abc123");

        Usuario user = new Cliente();
        user.setId(1L);
        user.setRol(TipoRol.CLIENTE);

        VerificationToken token = VerificationToken.builder()
                .token("abc123")
                .usado(false)
                .fechaExpiracion(LocalDateTime.now().minusMinutes(1))
                .build();

        when(usuarioRepository.findByEmail(request.getEmail()))
                .thenReturn(Optional.of(user));
        when(verificationTokenRepository.findByUsuarioIdAndTokenAndTipo(
                1L, "abc123", TipoTokenVerificacion.EMAIL_VERIFICATION))
                .thenReturn(Optional.of(token));

        assertThrows(IllegalArgumentException.class, () -> authenticationService.verifyEmail(request));
    }

    @Test
    void testVerifyEmailTokenYaActivo() {
        VerifyEmailRequestDto request = new VerifyEmailRequestDto();
        request.setEmail("verificar@mail.com");
        request.setVerificationCode("abc123");

        Usuario user = new Cliente();
        user.setId(1L);
        user.setActivo(true);

        VerificationToken token = VerificationToken.builder()
                .token("abc123")
                .usado(false)
                .fechaExpiracion(LocalDateTime.now().minusMinutes(1))
                .build();

        when(usuarioRepository.findByEmail(request.getEmail()))
                .thenReturn(Optional.of(user));
        assertThrows(IllegalArgumentException.class, () -> authenticationService.verifyEmail(request));
    }

    @Test
    void testVerifyEmailTokenUsuarioNoCliente() {
        VerifyEmailRequestDto request = new VerifyEmailRequestDto();
        request.setEmail("verificar@mail.com");
        request.setVerificationCode("abc123");

        Usuario user = new Cliente();
        user.setId(1L);
        user.setActivo(false);
        user.setRol(TipoRol.ADMIN);

        VerificationToken token = VerificationToken.builder()
                .token("abc123")
                .usado(false)
                .fechaExpiracion(LocalDateTime.now().minusMinutes(1))
                .build();

        when(usuarioRepository.findByEmail(request.getEmail()))
                .thenReturn(Optional.of(user));
        assertThrows(IllegalArgumentException.class, () -> authenticationService.verifyEmail(request));
    }

    @Test
    void testVerifyEmailExitoso() {
        VerifyEmailRequestDto request = new VerifyEmailRequestDto();
        request.setEmail("cliente@mail.com");
        request.setVerificationCode("abc123");

        Cliente user = new Cliente();
        user.setId(1L);
        user.setEmail("cliente@mail.com");
        user.setRol(TipoRol.CLIENTE);

        VerificationToken token = VerificationToken.builder()
                .token("abc123")
                .usado(false)
                .fechaExpiracion(LocalDateTime.now().plusHours(1))
                .build();

        when(usuarioRepository.findByEmail(request.getEmail()))
                .thenReturn(Optional.of(user));
        when(verificationTokenRepository.findByUsuarioIdAndTokenAndTipo(
                1L, "abc123", TipoTokenVerificacion.EMAIL_VERIFICATION))
                .thenReturn(Optional.of(token));
        when(verificationTokenRepository.findAllByUsuarioIdAndTipoAndUsadoFalse(
                1L, TipoTokenVerificacion.EMAIL_VERIFICATION))
                .thenReturn(List.of(token));

        authenticationService.verifyEmail(request);

        assertTrue(token.isUsado());
        verify(usuarioRepository).save(argThat(u -> u.isEmailVerificado()));
    }

    @Test
    void testSolicitarResetPasswordUsuarioNoExiste() {
        String email = "inexistente@mail.com";

        when(usuarioRepository.findByEmailAndActivoTrue(email))
                .thenReturn(Optional.empty());

        assertThrows(UsernameNotFoundException.class, () -> authenticationService.solicitarResetPassword(email));
    }

    @Test
    void testSolicitarResetPasswordUsuarioActivo() {
        String email = "usuario@mail.com";
        Cliente usuario = new Cliente();
        usuario.setId(1L);
        usuario.setEmail(email);
        usuario.setActivo(true);

        when(usuarioRepository.findByEmail(email))
                .thenReturn(Optional.of(usuario));

        assertThrows(
                UsernameNotFoundException.class,
                () -> authenticationService.resendVerificationEmail(email),
                "El usuario ya está activo."
        );
    }

    @Test
    void testSolicitarResetPasswordSinTokensPrevios() {
        String email = "usuario@mail.com";
        Cliente usuario = new Cliente();
        usuario.setId(1L);
        usuario.setEmail(email);

        when(usuarioRepository.findByEmailAndActivoTrue(email))
                .thenReturn(Optional.of(usuario));
        when(verificationTokenRepository.findAllByUsuarioIdAndTipoAndUsadoFalse(
                1L, TipoTokenVerificacion.PASSWORD_RESET))
                .thenReturn(List.of());

        when(verificationTokenRepository.save(any(VerificationToken.class)))
                .thenAnswer(i -> i.getArguments()[0]);

        authenticationService.solicitarResetPassword(email);

        verify(verificationTokenRepository).save(argThat(token ->
                token.getUsuario().equals(usuario)
                        && token.getTipo() == TipoTokenVerificacion.PASSWORD_RESET
                        && !token.isUsado()
                        && token.getFechaExpiracion().isAfter(LocalDateTime.now())
        ));
        verify(notificacionService).sendResetPasswordEmailAsync(eq(usuario), anyString());
    }

    @Test
    void testResendVerificationSinTokensPrevios() {
        String email = "usuario@mail.com";
        Cliente usuario = new Cliente();
        usuario.setId(1L);
        usuario.setEmail(email);

        when(usuarioRepository.findByEmail(email))
                .thenReturn(Optional.of(usuario));
        when(verificationTokenRepository.findAllByUsuarioIdAndTipoAndUsadoFalse(
                1L, TipoTokenVerificacion.EMAIL_VERIFICATION))
                .thenReturn(List.of());

        when(verificationTokenRepository.save(any(VerificationToken.class)))
                .thenAnswer(i -> i.getArguments()[0]);

        authenticationService.resendVerificationEmail(email);

        verify(verificationTokenRepository).save(argThat(token ->
                token.getUsuario().equals(usuario)
                        && token.getTipo() == TipoTokenVerificacion.EMAIL_VERIFICATION
                        && !token.isUsado()
                        && token.getFechaExpiracion().isAfter(LocalDateTime.now())
        ));
        verify(notificacionService).sendVerificationEmailAsync(eq(usuario), anyString());
    }

    @Test
    void testResendVerificationUsuarioNoExiste() {
        String email = "inexistente@mail.com";

        when(usuarioRepository.findByEmail(email))
                .thenReturn(Optional.empty());

        assertThrows(UsernameNotFoundException.class, () -> authenticationService.resendVerificationEmail(email));
    }

    @Test
    void testSolicitarResetPasswordConTokensPreviosPendientes() {
        String email = "usuario@mail.com";
        Cliente usuario = new Cliente();
        usuario.setId(1L);

        VerificationToken viejoToken1 = VerificationToken.builder().usado(false).build();
        VerificationToken viejoToken2 = VerificationToken.builder().usado(false).build();

        when(usuarioRepository.findByEmailAndActivoTrue(email))
                .thenReturn(Optional.of(usuario));
        when(verificationTokenRepository.findAllByUsuarioIdAndTipoAndUsadoFalse(
                1L, TipoTokenVerificacion.PASSWORD_RESET))
                .thenReturn(List.of(viejoToken1, viejoToken2));

        authenticationService.solicitarResetPassword(email);

        assertTrue(viejoToken1.isUsado());
        assertTrue(viejoToken2.isUsado());
        verify(verificationTokenRepository).saveAll(List.of(viejoToken1, viejoToken2));
        verify(verificationTokenRepository).save(argThat(nuevo ->
                nuevo.getUsuario().equals(usuario)
                        && nuevo.getTipo() == TipoTokenVerificacion.PASSWORD_RESET
                        && !nuevo.isUsado()
        ));
        verify(notificacionService).sendResetPasswordEmailAsync(eq(usuario), anyString());
    }

    @Test
    void testResendVerificationConTokensPreviosPendientes() {
        String email = "usuario@mail.com";
        Cliente usuario = new Cliente();
        usuario.setId(1L);

        VerificationToken viejoToken1 = VerificationToken.builder().usado(false).build();
        VerificationToken viejoToken2 = VerificationToken.builder().usado(false).build();

        when(usuarioRepository.findByEmail(email))
                .thenReturn(Optional.of(usuario));
        when(verificationTokenRepository.findAllByUsuarioIdAndTipoAndUsadoFalse(
                1L, TipoTokenVerificacion.EMAIL_VERIFICATION))
                .thenReturn(List.of(viejoToken1, viejoToken2));

        authenticationService.resendVerificationEmail(email);

        assertTrue(viejoToken1.isUsado());
        assertTrue(viejoToken2.isUsado());
        verify(verificationTokenRepository).saveAll(List.of(viejoToken1, viejoToken2));
        verify(verificationTokenRepository).save(argThat(nuevo ->
                nuevo.getUsuario().equals(usuario)
                        && nuevo.getTipo() == TipoTokenVerificacion.EMAIL_VERIFICATION
                        && !nuevo.isUsado()
        ));
        verify(notificacionService).sendVerificationEmailAsync(eq(usuario), anyString());
    }

    @Test
    void testSolicitarResetPasswordClienteNoExiste() {
        String email = "inexistente@mail.com";

        when(usuarioRepository.findByEmailAndActivoTrue(email))
                .thenReturn(Optional.empty());

        assertThrows(UsernameNotFoundException.class, () -> authenticationService.solicitarResetPasswordCliente(email));
    }

    @Test
    void testSolicitarResetPasswordClienteNoEsCliente() {
        String email = "admin@mail.com";
        Administrador admin = new Administrador();
        admin.setEmail(email);

        when(usuarioRepository.findByEmailAndActivoTrue(email))
                .thenReturn(Optional.of(admin));

        assertThrows(BusinessException.class, () -> authenticationService.solicitarResetPasswordCliente(email));
    }

    @Test
    void testSolicitarResetPasswordClienteSinTokensPrevios() {
        String email = "cliente@mail.com";
        Cliente cliente = new Cliente();
        cliente.setId(1L);
        cliente.setRol(TipoRol.CLIENTE);
        cliente.setEmail(email);

        when(usuarioRepository.findByEmailAndActivoTrue(email)).thenReturn(Optional.of(cliente));
        when(verificationTokenRepository.findAllByUsuarioIdAndTipoAndUsadoFalse(
                1L, TipoTokenVerificacion.PASSWORD_RESET)).thenReturn(List.of());

        when(verificationTokenRepository.save(any(VerificationToken.class)))
                .thenAnswer(i -> i.getArguments()[0]);

        authenticationService.solicitarResetPasswordCliente(email);

        verify(verificationTokenRepository).save(argThat(token ->
                token.getUsuario().equals(cliente)
                        && token.getTipo() == TipoTokenVerificacion.PASSWORD_RESET
                        && !token.isUsado()
                        && token.getFechaExpiracion().isAfter(LocalDateTime.now())
        ));
        verify(notificacionService).sendResetPasswordEmailAsync(eq(cliente), anyString());
    }

    @Test
    void testSolicitarResetPasswordClienteConTokensAnteriores() {
        String email = "cliente@mail.com";
        Cliente cliente = new Cliente();
        cliente.setId(1L);
        cliente.setRol(TipoRol.CLIENTE);
        cliente.setEmail(email);

        VerificationToken viejo1 = VerificationToken.builder().usado(false).build();
        VerificationToken viejo2 = VerificationToken.builder().usado(false).build();

        when(usuarioRepository.findByEmailAndActivoTrue(email)).thenReturn(Optional.of(cliente));
        when(verificationTokenRepository.findAllByUsuarioIdAndTipoAndUsadoFalse(
                1L, TipoTokenVerificacion.PASSWORD_RESET)).thenReturn(List.of(viejo1, viejo2));

        authenticationService.solicitarResetPasswordCliente(email);

        assertTrue(viejo1.isUsado());
        assertTrue(viejo2.isUsado());
        verify(verificationTokenRepository).saveAll(List.of(viejo1, viejo2));
        verify(verificationTokenRepository).save(argThat(token ->
                token.getUsuario().equals(cliente)
                        && token.getTipo() == TipoTokenVerificacion.PASSWORD_RESET
                        && !token.isUsado()
        ));
        verify(notificacionService).sendResetPasswordEmailAsync(eq(cliente), anyString());
    }

    @Test
    void testResetearPasswordUsuarioNoEncontrado() {
        ResetPasswordRequestDto request = new ResetPasswordRequestDto();
        request.setEmail("inexistente@mail.com");
        request.setVerificationCode("abc123");
        request.setNewPassword("NuevaPass1!");
        request.setConfirmPassword("NuevaPass1!");

        when(usuarioRepository.findByEmailAndActivoTrue("inexistente@mail.com"))
                .thenReturn(Optional.empty());

        assertThrows(UsernameNotFoundException.class, () -> authenticationService.resetearPassword(request));
    }

    @Test
    void testResetearPasswordNoCoinciden() {
        ResetPasswordRequestDto request = new ResetPasswordRequestDto();
        request.setEmail("cliente@mail.com");
        request.setVerificationCode("abc123");
        request.setNewPassword("NuevaPass1!");
        request.setConfirmPassword("OtraPass1!");

        Cliente cliente = new Cliente();
        cliente.setId(1L);
        cliente.setEmail("cliente@mail.com");

        VerificationToken token = VerificationToken.builder()
                .usado(false)
                .fechaExpiracion(LocalDateTime.now().plusMinutes(10))
                .build();

        when(usuarioRepository.findByEmailAndActivoTrue("cliente@mail.com"))
                .thenReturn(Optional.of(cliente));
        when(verificationTokenRepository.findByUsuarioIdAndTokenAndTipo(
                1L, "abc123", TipoTokenVerificacion.PASSWORD_RESET))
                .thenReturn(Optional.of(token));

        assertThrows(IllegalArgumentException.class, () -> authenticationService.resetearPassword(request));
    }

    @Test
    void testResetearPasswordIgualAAnterior() {
        ResetPasswordRequestDto request = new ResetPasswordRequestDto();
        request.setEmail("cliente@mail.com");
        request.setVerificationCode("abc123");
        request.setNewPassword("NuevaPass1!");
        request.setConfirmPassword("NuevaPass1!");

        Cliente cliente = new Cliente();
        cliente.setId(1L);
        cliente.setEmail("cliente@mail.com");
        cliente.setPassword("hashedActual");

        VerificationToken token = VerificationToken.builder()
                .usado(false)
                .fechaExpiracion(LocalDateTime.now().plusMinutes(10))
                .build();

        when(usuarioRepository.findByEmailAndActivoTrue("cliente@mail.com"))
                .thenReturn(Optional.of(cliente));
        when(verificationTokenRepository.findByUsuarioIdAndTokenAndTipo(
                1L, "abc123", TipoTokenVerificacion.PASSWORD_RESET))
                .thenReturn(Optional.of(token));
        when(passwordEncoder.matches("NuevaPass1!", "hashedActual"))
                .thenReturn(true); 

        assertThrows(IllegalArgumentException.class, () -> authenticationService.resetearPassword(request));
    }

    @Test
    void testResetearPasswordTokenInvalido() {
        ResetPasswordRequestDto request = new ResetPasswordRequestDto();
        request.setEmail("cliente@mail.com");
        request.setVerificationCode("invalido");
        request.setNewPassword("NuevaPass1!");
        request.setConfirmPassword("NuevaPass1!");

        Cliente cliente = new Cliente();
        cliente.setId(1L);

        when(usuarioRepository.findByEmailAndActivoTrue("cliente@mail.com"))
                .thenReturn(Optional.of(cliente));

        when(verificationTokenRepository.findByUsuarioIdAndTokenAndTipo(
                1L, "invalido", TipoTokenVerificacion.PASSWORD_RESET))
                .thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class, () -> authenticationService.resetearPassword(request));
    }

    @Test
    void testResetearPasswordTokenUsado() {
        ResetPasswordRequestDto request = new ResetPasswordRequestDto();
        request.setEmail("cliente@mail.com");
        request.setVerificationCode("abc123");
        request.setNewPassword("NuevaPass1!");
        request.setConfirmPassword("NuevaPass1!");

        Cliente cliente = new Cliente();
        cliente.setId(1L);

        VerificationToken token = VerificationToken.builder()
                .usado(true)
                .fechaExpiracion(LocalDateTime.now().plusHours(1))
                .build();

        when(usuarioRepository.findByEmailAndActivoTrue("cliente@mail.com"))
                .thenReturn(Optional.of(cliente));
        when(verificationTokenRepository.findByUsuarioIdAndTokenAndTipo(
                1L, "abc123", TipoTokenVerificacion.PASSWORD_RESET))
                .thenReturn(Optional.of(token));

        assertThrows(IllegalArgumentException.class, () -> authenticationService.resetearPassword(request));
    }

    @Test
    void testResetearPasswordTokenExpirado() {
        ResetPasswordRequestDto request = new ResetPasswordRequestDto();
        request.setEmail("cliente@mail.com");
        request.setVerificationCode("abc123");
        request.setNewPassword("NuevaPass1!");
        request.setConfirmPassword("NuevaPass1!");

        Cliente cliente = new Cliente();
        cliente.setId(1L);

        VerificationToken token = VerificationToken.builder()
                .usado(false)
                .fechaExpiracion(LocalDateTime.now().minusMinutes(5))
                .build();

        when(usuarioRepository.findByEmailAndActivoTrue("cliente@mail.com"))
                .thenReturn(Optional.of(cliente));
        when(verificationTokenRepository.findByUsuarioIdAndTokenAndTipo(
                1L, "abc123", TipoTokenVerificacion.PASSWORD_RESET))
                .thenReturn(Optional.of(token));

        assertThrows(IllegalArgumentException.class, () -> authenticationService.resetearPassword(request));
    }

    @Test
    void testResetearPasswordExitoso() {
        ResetPasswordRequestDto request = new ResetPasswordRequestDto();
        request.setEmail("cliente@mail.com");
        request.setVerificationCode("abc123");
        request.setNewPassword("NuevaPass1!");
        request.setConfirmPassword("NuevaPass1!");

        Cliente cliente = new Cliente();
        cliente.setId(1L);

        VerificationToken token = VerificationToken.builder()
                .usado(false)
                .fechaExpiracion(LocalDateTime.now().plusHours(1))
                .build();

        when(usuarioRepository.findByEmailAndActivoTrue("cliente@mail.com"))
                .thenReturn(Optional.of(cliente));
        when(verificationTokenRepository.findByUsuarioIdAndTokenAndTipo(
                1L, "abc123", TipoTokenVerificacion.PASSWORD_RESET))
                .thenReturn(Optional.of(token));
        when(passwordEncoder.encode("NuevaPass1!")).thenReturn("hashed");

        authenticationService.resetearPassword(request);

        assertEquals("hashed", cliente.getPassword());
        assertTrue(token.isUsado());
        verify(usuarioRepository).save(cliente);
    }

    @Test
    void testVerifyResetCodeUsuarioNoEncontrado() {
        VerifyResetCodeRequestDto request = new VerifyResetCodeRequestDto();
        request.setEmail("inexistente@mail.com");
        request.setVerificationCode("abc123");

        when(usuarioRepository.findByEmailAndActivoTrue("inexistente@mail.com"))
                .thenReturn(Optional.empty());

        assertThrows(UsernameNotFoundException.class, () -> authenticationService.verifyResetCode(request));
    }

    @Test
    void testVerifyResetCodeTokenNoExiste() {
        VerifyResetCodeRequestDto request = new VerifyResetCodeRequestDto();
        request.setEmail("cliente@mail.com");
        request.setVerificationCode("invalido");

        Cliente cliente = new Cliente();
        cliente.setId(1L);

        when(usuarioRepository.findByEmailAndActivoTrue("cliente@mail.com"))
                .thenReturn(Optional.of(cliente));
        when(verificationTokenRepository.findByUsuarioIdAndTokenAndTipo(
                1L, "invalido", TipoTokenVerificacion.PASSWORD_RESET))
                .thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class, () -> authenticationService.verifyResetCode(request));
    }

    @Test
    void testVerifyResetCodeTokenUsado() {
        VerifyResetCodeRequestDto request = new VerifyResetCodeRequestDto();
        request.setEmail("cliente@mail.com");
        request.setVerificationCode("abc123");

        Cliente cliente = new Cliente();
        cliente.setId(1L);

        VerificationToken token = VerificationToken.builder()
                .usado(true)
                .fechaExpiracion(LocalDateTime.now().plusHours(1))
                .build();

        when(usuarioRepository.findByEmailAndActivoTrue("cliente@mail.com"))
                .thenReturn(Optional.of(cliente));
        when(verificationTokenRepository.findByUsuarioIdAndTokenAndTipo(
                1L, "abc123", TipoTokenVerificacion.PASSWORD_RESET))
                .thenReturn(Optional.of(token));

        assertThrows(IllegalArgumentException.class, () -> authenticationService.verifyResetCode(request));
    }

    @Test
    void testVerifyResetCodeTokenExpirado() {
        VerifyResetCodeRequestDto request = new VerifyResetCodeRequestDto();
        request.setEmail("cliente@mail.com");
        request.setVerificationCode("abc123");

        Cliente cliente = new Cliente();
        cliente.setId(1L);

        VerificationToken token = VerificationToken.builder()
                .usado(false)
                .fechaExpiracion(LocalDateTime.now().minusMinutes(1))
                .build();

        when(usuarioRepository.findByEmailAndActivoTrue("cliente@mail.com"))
                .thenReturn(Optional.of(cliente));
        when(verificationTokenRepository.findByUsuarioIdAndTokenAndTipo(
                1L, "abc123", TipoTokenVerificacion.PASSWORD_RESET))
                .thenReturn(Optional.of(token));

        assertThrows(IllegalArgumentException.class, () -> authenticationService.verifyResetCode(request));
    }

    @Test
    void testVerifyResetCodeExitoso() {
        VerifyResetCodeRequestDto request = new VerifyResetCodeRequestDto();
        request.setEmail("cliente@mail.com");
        request.setVerificationCode("abc123");

        Cliente cliente = new Cliente();
        cliente.setId(1L);

        VerificationToken token = VerificationToken.builder()
                .usado(false)
                .fechaExpiracion(LocalDateTime.now().plusMinutes(10))
                .build();

        when(usuarioRepository.findByEmailAndActivoTrue("cliente@mail.com"))
                .thenReturn(Optional.of(cliente));
        when(verificationTokenRepository.findByUsuarioIdAndTokenAndTipo(
                1L, "abc123", TipoTokenVerificacion.PASSWORD_RESET))
                .thenReturn(Optional.of(token));

        assertDoesNotThrow(() -> authenticationService.verifyResetCode(request));
    }

    @Test
    void testChangePasswordUsuarioNoExiste() {
        ChangePasswordRequestDto request = new ChangePasswordRequestDto();
        request.setCurrentPassword("Vieja123!");
        request.setNewPassword("Nueva123!");
        request.setConfirmPassword("Nueva123!");

        when(usuarioRepository.findByEmailAndActivoTrue("user@mail.com"))
                .thenReturn(Optional.empty());

        assertThrows(UsernameNotFoundException.class,
                () -> authenticationService.changePassword("user@mail.com", request));
    }

    @Test
    void testChangePasswordContraseñaActualIncorrecta() {
        ChangePasswordRequestDto request = new ChangePasswordRequestDto();
        request.setCurrentPassword("Vieja123!");
        request.setNewPassword("Nueva123!");
        request.setConfirmPassword("Nueva123!");

        Cliente usuario = new Cliente();
        usuario.setEmail("user@mail.com");
        usuario.setPassword("hashedActual");

        when(usuarioRepository.findByEmailAndActivoTrue("user@mail.com"))
                .thenReturn(Optional.of(usuario));
        when(passwordEncoder.matches("Vieja123!", "hashedActual")).thenReturn(false);

        assertThrows(IllegalArgumentException.class,
                () -> authenticationService.changePassword("user@mail.com", request));
    }

    @Test
    void testChangePasswordNuevaYConfirmacionNoCoinciden() {
        ChangePasswordRequestDto request = new ChangePasswordRequestDto();
        request.setCurrentPassword("Vieja123!");
        request.setNewPassword("Nueva123!");
        request.setConfirmPassword("Distinta123!");

        Cliente usuario = new Cliente();
        usuario.setEmail("user@mail.com");
        usuario.setPassword("hashedActual");

        when(usuarioRepository.findByEmailAndActivoTrue("user@mail.com"))
                .thenReturn(Optional.of(usuario));
        when(passwordEncoder.matches("Vieja123!", "hashedActual")).thenReturn(true);

        assertThrows(IllegalArgumentException.class,
                () -> authenticationService.changePassword("user@mail.com", request));
    }

    @Test
    void testChangePasswordNuevaIgualALaAnterior() {
        ChangePasswordRequestDto request = new ChangePasswordRequestDto();
        request.setCurrentPassword("Vieja123!");
        request.setNewPassword("Vieja123!");
        request.setConfirmPassword("Vieja123!");

        Cliente usuario = new Cliente();
        usuario.setEmail("user@mail.com");
        usuario.setPassword("hashedActual");

        when(usuarioRepository.findByEmailAndActivoTrue("user@mail.com"))
                .thenReturn(Optional.of(usuario));
        when(passwordEncoder.matches("Vieja123!", "hashedActual")).thenReturn(true); 
        when(passwordEncoder.matches("Vieja123!", "hashedActual")).thenReturn(true); 

        assertThrows(IllegalArgumentException.class,
                () -> authenticationService.changePassword("user@mail.com", request));
    }

    @Test
    void testChangePasswordExitoso() {
        ChangePasswordRequestDto request = new ChangePasswordRequestDto();
        request.setCurrentPassword("Vieja123!");
        request.setNewPassword("Nueva123!");
        request.setConfirmPassword("Nueva123!");

        Cliente usuario = new Cliente();
        usuario.setEmail("user@mail.com");
        usuario.setPassword("hashedActual");

        when(usuarioRepository.findByEmailAndActivoTrue("user@mail.com"))
                .thenReturn(Optional.of(usuario));
        when(passwordEncoder.matches("Vieja123!", "hashedActual")).thenReturn(true); 
        when(passwordEncoder.matches("Nueva123!", "hashedActual")).thenReturn(false);
        when(passwordEncoder.encode("Nueva123!")).thenReturn("hashedNueva");

        authenticationService.changePassword("user@mail.com", request);

        assertEquals("hashedNueva", usuario.getPassword());
        verify(usuarioRepository).save(usuario);
    }
}
