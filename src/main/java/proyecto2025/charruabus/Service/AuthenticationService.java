package proyecto2025.charruabus.Service;

import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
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
import proyecto2025.charruabus.Type.TipoDispositivo;
import proyecto2025.charruabus.Type.TipoRol;
import proyecto2025.charruabus.Type.TipoToken;
import proyecto2025.charruabus.Type.TipoTokenVerificacion;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.Random;

@Service
@RequiredArgsConstructor
public class AuthenticationService {
    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuthenticationManager authenticationManager;
    private final TokenRepository tokenRepository;
    private final TokenMobileAppRepository tokenMobileAppRepository;
    private final VerificationTokenRepository verificationTokenRepository;
    private final NotificacionService notificacionService;

    @Transactional
    public void registrarCliente(RegistrarClienteDto request) {
        if(usuarioRepository.findByEmail(request.getEmail()).isPresent()) {
            throw new EmailAlreadyUsedException("Ya existe un usuario con ese email");
        }

        Cliente newUser = registrarCienteRequestDtoToCliente(request);
        newUser.setPassword(passwordEncoder.encode(request.getPassword()));

        Usuario savedUser = usuarioRepository.save(newUser);

        String token = generateVerificationCode();

        VerificationToken verificationToken = VerificationToken.builder()
                .usuario(savedUser)
                .token(token)
                .tipo(TipoTokenVerificacion.EMAIL_VERIFICATION)
                .fechaExpiracion(LocalDateTime.now().plusHours(2))
                .usado(false)
                .build();

        verificationTokenRepository.save(verificationToken);

        // Enviar email de verificación en vez de login inmediato
        notificacionService.sendVerificationEmailAsync(savedUser, token);
    }

    @Transactional
    public String login(LoginRequestDto request) {
        try {
            authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(
                            request.getEmail(),
                            request.getPassword()
                    )
            );
        } catch (DisabledException e) {
            throw new EmailNotVerifiedException(
                    "Debes verificar tu correo o tu cuenta está desactivada"
            );
        } catch (AuthenticationException ex) {
            throw new BadCredentialsException("Credenciales erróneas");
        }

        Usuario user = usuarioRepository
                .findByEmailAndActivoTrue(request.getEmail())
                .orElseThrow(() -> new UsernameNotFoundException("Usuario no encontrado."));

        return generateLogin(user, TipoDispositivo.WEB);
    }

    @Transactional
    public String loginMobile(LoginRequestMobileDto request) {
        try {
            authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(
                            request.getEmail(),
                            request.getPassword()
                    )
            );
        } catch (DisabledException e) {
            throw new EmailNotVerifiedException(
                    "Debes verificar tu correo o tu cuenta está desactivada"
            );
        } catch (AuthenticationException ex) {
            throw new BadCredentialsException("Credenciales erróneas");
        }

        Usuario user = usuarioRepository
                .findByEmailAndActivoTrue(request.getEmail())
                .orElseThrow(() -> new UsernameNotFoundException("Usuario no encontrado."));

        if(user.getRol() != TipoRol.CLIENTE) {
            throw new IllegalArgumentException(
                    "La app móvil es de uso exclusivo para CLIENTES"
            );        }

        String deviceToken = request.getDeviceToken();
        if (deviceToken == null || deviceToken.isBlank()) {
            throw new IllegalArgumentException(
                    "El deviceToken es obligatorio para login móvil"
            );
        }

        Cliente cliente  = (Cliente) user;
        TokenMobileApp tokenMobile = tokenMobileAppRepository
                .findByDeviceToken(request.getDeviceToken())
                .orElseGet(() -> {
                    TokenMobileApp t = new TokenMobileApp();
                    t.setToken(request.getDeviceToken());
                    return t;
                });

        if (!Objects.equals(
                tokenMobile.getCliente() != null ? tokenMobile.getCliente().getId() : null,
                cliente.getId())) {
            tokenMobile.setCliente(cliente);
            tokenMobileAppRepository.save(tokenMobile);
        }

        return generateLogin(user, TipoDispositivo.MOBILE);
    }

    @Transactional
    public void verifyEmail(VerifyEmailRequestDto request) {
        Usuario user = usuarioRepository
                .findByEmail(request.getEmail())
                .orElseThrow(() -> new UsernameNotFoundException("Usuario no encontrado."));

        if (user.isActivo() || !user.getRol().equals(TipoRol.CLIENTE)) {
            throw new IllegalArgumentException("Usuario no habilitado para verificar el email");
        }

        VerificationToken verificationToken = verificationTokenRepository
                .findByUsuarioIdAndTokenAndTipo(
                        user.getId(),
                        request.getVerificationCode(),
                        TipoTokenVerificacion.EMAIL_VERIFICATION
                )
                .orElseThrow(() -> new IllegalArgumentException("Código inválido o expirado"));

        if (verificationToken.isUsado() || verificationToken.getFechaExpiracion().isBefore(LocalDateTime.now())) {
            throw new IllegalArgumentException("Código inválido o expirado");
        }

        // Carga los tokens no usados (incluye el actual).
        List<VerificationToken> pending = verificationTokenRepository
                .findAllByUsuarioIdAndTipoAndUsadoFalse(
                        user.getId(),
                        TipoTokenVerificacion.EMAIL_VERIFICATION
                );

        // Marca cada uno como usado
        pending.forEach(token -> token.setUsado(true));
        verificationTokenRepository.saveAll(pending);

        // Verifica el usuario
        user.setEmailVerificado(true);
        user.setActivo(true);
        usuarioRepository.save(user);
    }

    @Transactional
    public void solicitarResetPassword(String email) {
        // Verificar existencia de usuario activo
        Usuario usuario = usuarioRepository
                .findByEmailAndActivoTrue(email)
                .orElseThrow(() -> new UsernameNotFoundException("El correo ingresado no existe o la cuenta está inactiva."));

        generarYEnviarResetPassword(usuario);
    }

    @Transactional
    public void resendVerificationEmail(String email) {
        // Verificar existencia de usuario activo
        Usuario usuario = usuarioRepository
                .findByEmail(email)
                .orElseThrow(() -> new UsernameNotFoundException("El correo ingresado no existe."));

        if (usuario.isActivo()) throw new UsernameNotFoundException("El usuario ya está activo.");

        // Invalidar (marcar como usados) todos los tokens EMAIL_VERIFICATION pendientes:
        List<VerificationToken> pendientes = verificationTokenRepository
                .findAllByUsuarioIdAndTipoAndUsadoFalse(
                        usuario.getId(),
                        TipoTokenVerificacion.EMAIL_VERIFICATION
                );

        if (!pendientes.isEmpty()) {
            pendientes.forEach(tokenAntiguo -> tokenAntiguo.setUsado(true));
            verificationTokenRepository.saveAll(pendientes);
        }

        // Generar token de tipo EMAIL_VERIFICATION
        String token = generateVerificationCode();

        VerificationToken resetToken = VerificationToken.builder()
                .usuario(usuario)
                .token(token)
                .tipo(TipoTokenVerificacion.EMAIL_VERIFICATION)
                .fechaExpiracion(LocalDateTime.now().plusHours(2))
                .usado(false)
                .build();

        verificationTokenRepository.save(resetToken);

        // Enviar correo al usuario con el codigo de verificacion
        notificacionService.sendVerificationEmailAsync(usuario, token);
    }

    @Transactional
    public void solicitarResetPasswordCliente(String email) {
        // Verificar existencia de usuario activo y si es cliente
        Usuario usuario = usuarioRepository
                .findByEmailAndActivoTrue(email)
                .orElseThrow(() -> new UsernameNotFoundException("El correo ingresado no existe o la cuenta está inactiva."));

        if (usuario.getRol() != TipoRol.CLIENTE) throw new BusinessException("Solo los clientes pueden resetear su contraseña desde la app");

        generarYEnviarResetPassword(usuario);
    }

    public void generarYEnviarResetPassword(Usuario usuario) {
        // Invalidar (marcar como usados) todos los tokens PASSWORD_RESET pendientes:
        List<VerificationToken> pendientes = verificationTokenRepository
                .findAllByUsuarioIdAndTipoAndUsadoFalse(
                    usuario.getId(),
                    TipoTokenVerificacion.PASSWORD_RESET
                );

        if (!pendientes.isEmpty()) {
            pendientes.forEach(tokenAntiguo -> tokenAntiguo.setUsado(true));
            verificationTokenRepository.saveAll(pendientes);
        }

        // Generar token de tipo PASSWORD_RESET
        String token = generateVerificationCode();

        VerificationToken resetToken = VerificationToken.builder()
                .usuario(usuario)
                .token(token)
                .tipo(TipoTokenVerificacion.PASSWORD_RESET)
                .fechaExpiracion(LocalDateTime.now().plusHours(2))
                .usado(false)
                .build();

        verificationTokenRepository.save(resetToken);

        // Enviar correo al usuario con el codigo de verificacion
        notificacionService.sendResetPasswordEmailAsync(usuario, token);
    }

    @Transactional
    public void resetearPassword(ResetPasswordRequestDto request) {
        // Verificar que el usuario con ese email exista y esté activo
        Usuario usuario = usuarioRepository
                .findByEmailAndActivoTrue(request.getEmail())
                .orElseThrow(() -> new UsernameNotFoundException("El correo ingresado no existe o la cuenta está inactiva."));

        // Buscar el token de tipo PASSWORD_RESET mediante email + token + tipo
        VerificationToken verificationToken = verificationTokenRepository
                .findByUsuarioIdAndTokenAndTipo(
                        usuario.getId(),
                        request.getVerificationCode(),
                        TipoTokenVerificacion.PASSWORD_RESET
                )
                .orElseThrow(() -> new IllegalArgumentException("Código inválido."));

        // Validar que no esté usado ni expirado
        if (verificationToken.isUsado() || verificationToken.getFechaExpiracion().isBefore(LocalDateTime.now())) {
            throw new IllegalArgumentException("Código inválido o expirado.");
        }

        // Verificar que las contraseñas coincidan
        if (!request.getNewPassword().equals(request.getConfirmPassword())) {
            throw new IllegalArgumentException("Las contraseñas no coinciden.");
        }

        // Validar que la nueva contraseña sea distinta a la anterior
        if (passwordEncoder.matches(request.getNewPassword(), usuario.getPassword())) {
            throw new IllegalArgumentException("La nueva contraseña debe ser distinta a la anterior.");
        }

        // Actualizar la contraseña del usuario (codificada)
        usuario.setPassword(passwordEncoder.encode(request.getNewPassword()));
        usuarioRepository.save(usuario);

        // Marcar el token como usado e invalidarlo
        verificationToken.setUsado(true);
        verificationTokenRepository.save(verificationToken);
    }

    public void verifyResetCode(VerifyResetCodeRequestDto request) {
        // Verificar que el usuario exista y esté activo
        Usuario usuario = usuarioRepository
                .findByEmailAndActivoTrue(request.getEmail())
                .orElseThrow(() -> new UsernameNotFoundException(
                        "El correo ingresado no existe o la cuenta está inactiva."));

        // Buscar el token de tipo PASSWORD_RESET mediante email + token + tipo
        VerificationToken verificationToken = verificationTokenRepository
                .findByUsuarioIdAndTokenAndTipo(
                        usuario.getId(),
                        request.getVerificationCode(),
                        TipoTokenVerificacion.PASSWORD_RESET
                )
                .orElseThrow(() -> new IllegalArgumentException("Código inválido."));

        // Verificar que no esté usado ni expirado
        if (verificationToken.isUsado() || verificationToken.getFechaExpiracion().isBefore(LocalDateTime.now())) {
            throw new IllegalArgumentException("Código inválido o expirado.");
        }
    }

    @Transactional
    public void changePassword(String username, ChangePasswordRequestDto request) {
        Usuario usuario = usuarioRepository
                .findByEmailAndActivoTrue(username)
                .orElseThrow(() -> new UsernameNotFoundException(
                        "Usuario autenticado no encontrado o cuenta inactiva."));

        // Verificar que la contraseña actual coincida
        if (!passwordEncoder.matches(request.getCurrentPassword(), usuario.getPassword())) {
            throw new IllegalArgumentException("La contraseña actual es incorrecta.");
        }

        // Verificar que la nueva contraseña y su confirmación coincidan
        if (!request.getNewPassword().equals(request.getConfirmPassword())) {
            throw new IllegalArgumentException("La nueva contraseña y la confirmación no coinciden.");
        }

        // Verificar que la nueva contraseña sea distinta a la anterior
        if (passwordEncoder.matches(request.getNewPassword(), usuario.getPassword())) {
            throw new IllegalArgumentException("La nueva contraseña debe ser distinta a la anterior.");
        }

        // Actualizar la contraseña
        usuario.setPassword(passwordEncoder.encode(request.getNewPassword()));
        usuarioRepository.save(usuario);
    }

    private String generateLogin(Usuario user, TipoDispositivo tipoDispositivo) {
        String jwtToken = jwtService.generateToken(user, tipoDispositivo);

        revokeAllUserTokens(user);
        saveUserToken(user, jwtToken, tipoDispositivo);

        return jwtToken;
    }

    public void revokeAllUserTokens(Usuario user) {
        List<Token> validUserTokens = tokenRepository.findAllValidTokenByUser(user.getId());

        if (!validUserTokens.isEmpty()) {
            validUserTokens.forEach(token -> {
                token.setRevocado(true);
            });
            tokenRepository.saveAll(validUserTokens);
        }
    }

    private void saveUserToken(Usuario user, String jwtToken, TipoDispositivo tipoDispositivo) {
        Token token = Token.builder()
                .usuario(user)
                .token(jwtToken)
                .tokenType(TipoToken.BEARER)
                .tipoDispositivo(tipoDispositivo)
                .revocado(false)
                .esTokenRefresco(false)
                .build();
        tokenRepository.save(token);
    }

    private Cliente registrarCienteRequestDtoToCliente(RegistrarClienteDto request) {
        return Cliente.builder()
                .nombre(request.getNombre())
                .apellido(request.getApellido())
                .documento(request.getDocumento())
                .tipoDocumento(request.getTipoDocumento())
                .fechaNacimiento(request.getFechaNacimiento())
                .rol(TipoRol.CLIENTE)
                .email(request.getEmail())
                .activo(false)
                .emailVerificado(false)
                .situacionLaboral(request.getSituacionLaboral())
                .build();
    }

    private String generateVerificationCode() {
        Random random = new Random();
        int code = random.nextInt(900000) + 100000;
        return String.valueOf(code);
    }
}
