package proyecto2025.charruabus.Controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import proyecto2025.charruabus.Dto.Auth.*;
import proyecto2025.charruabus.Dto.Usuario.RegistrarClienteDto;
import proyecto2025.charruabus.Response.ApiResponse;
import proyecto2025.charruabus.Service.AuthenticationService;

@Tag(
        name = "Autenticación",
        description = "Registro de clientes, login web/mobile y verificación de email"
)
@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthenticationController {
    private final AuthenticationService authService;

    @PostMapping("/registrar")
    @Operation(summary = "Registrar un nuevo cliente")
    public ResponseEntity<ApiResponse<Void>> registrarCliente(@Valid @RequestBody RegistrarClienteDto requestDto) {
        authService.registrarCliente(requestDto);
        ApiResponse<Void> resp = new ApiResponse<>(null,
                "Registro exitoso. Revisa tu correo para verificar tu cuenta.");
        return ResponseEntity.status(HttpStatus.CREATED).body(resp);
    }

    @PostMapping("/login")
    @Operation(summary = "Login de usuario (web)")
    public ResponseEntity<ApiResponse<AuthenticationResponseDto>> loginWeb(@Valid @RequestBody LoginRequestDto requestDto) {
        final String token = authService.login(requestDto);
        final AuthenticationResponseDto responseDto = new AuthenticationResponseDto(token);
        ApiResponse<AuthenticationResponseDto> response = new ApiResponse<AuthenticationResponseDto>(
                responseDto, "Login exitoso");
        return ResponseEntity.ok(response);
    }

    @PostMapping("/login-mobile")
    @Operation(summary = "Login de usuario (mobile)")
    public ResponseEntity<ApiResponse<AuthenticationResponseDto>> loginMobile(@Valid @RequestBody LoginRequestMobileDto requestDto) {
        final String token = authService.loginMobile(requestDto);
        final AuthenticationResponseDto responseDto = new AuthenticationResponseDto(token);
        ApiResponse<AuthenticationResponseDto> response = new ApiResponse<AuthenticationResponseDto>(
                responseDto, "Login exitoso");
        return ResponseEntity.ok(response);
    }

    @PostMapping("/verify-email")
    @Operation(summary = "Verificar email de usuario")
    public ResponseEntity<ApiResponse<Void>> verifyEmail(@Valid @RequestBody VerifyEmailRequestDto request) {
        authService.verifyEmail(request);
        ApiResponse<Void> response = new ApiResponse<>(null,
                "¡Email verificado con éxito! Ya puedes iniciar sesión.");
        return ResponseEntity.ok(response);
    }

    @PostMapping("/resend-verification")
    @Operation(summary = "Solicitar reenvío de email de verificación de correo")
    public ResponseEntity<ApiResponse<Void>> resendVerification(@Valid @RequestBody ResendVerificationRequestDto request) {
        authService.resendVerificationEmail(request.getEmail());
        ApiResponse<Void> response = new ApiResponse<>(null,
                "Código de verificación enviado a su correo electrónico.");
        return ResponseEntity.ok(response);
    }

    @PostMapping("/forgot-password")
    @Operation(summary = "Solicitar restablecimiento de contraseña")
    public ResponseEntity<ApiResponse<Void>> forgotPassword(@Valid @RequestBody ForgotPasswordRequestDto request) {
        authService.solicitarResetPassword(request.getEmail());
        ApiResponse<Void> response = new ApiResponse<>(null,
                "Código de recuperación enviado a su correo electrónico.");
        return ResponseEntity.ok(response);
    }

    @PostMapping("/cliente/forgot-password")
    @Operation(summary = "Solicitar restablecimiento de contraseña desde app")
    public ResponseEntity<ApiResponse<Void>> forgotPasswordCliente(@Valid @RequestBody ForgotPasswordRequestDto request) {
        authService.solicitarResetPasswordCliente(request.getEmail());
        ApiResponse<Void> response = new ApiResponse<>(null,
                "Si el correo existe y la cuenta está activa, se ha enviado el código de recuperación.");
        return ResponseEntity.ok(response);
    }

    @PostMapping("/verify-reset-code")
    @Operation(summary = "Verificar código de restablecimiento de contraseña")
    public ResponseEntity<ApiResponse<Void>> verifyResetCode(
            @Valid @RequestBody VerifyResetCodeRequestDto request
    ) {
        authService.verifyResetCode(request);
        ApiResponse<Void> response = new ApiResponse<>(null,
                "Código válido. Ya puedes ingresar tu nueva contraseña.");
        return ResponseEntity.ok(response);
    }

    @PostMapping("/reset-password")
    @Operation(summary = "Restablecer contraseña con código y email")
    public ResponseEntity<ApiResponse<Void>> resetPassword(
            @Valid @RequestBody ResetPasswordRequestDto request
    ) {
        authService.resetearPassword(request);
        ApiResponse<Void> response = new ApiResponse<>(null,
                "Contraseña restablecida con éxito. Ya puedes iniciar sesión con tu nueva contraseña.");
        return ResponseEntity.ok(response);
    }
}