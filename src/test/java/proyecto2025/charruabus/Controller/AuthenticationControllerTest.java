package proyecto2025.charruabus.Controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import proyecto2025.charruabus.Dto.Auth.*;
import proyecto2025.charruabus.Dto.Usuario.RegistrarClienteDto;
import proyecto2025.charruabus.Filter.JwtTokenValidatorFilter;
import proyecto2025.charruabus.Service.AuthenticationService;
import proyecto2025.charruabus.Service.JwtService;
import proyecto2025.charruabus.Type.TipoCategoriaCliente;
import proyecto2025.charruabus.Type.TipoDocumento;

import java.time.LocalDate;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = AuthenticationController.class, excludeFilters = {
        @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = JwtTokenValidatorFilter.class)
})
@AutoConfigureMockMvc(addFilters = false)
class AuthenticationControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AuthenticationService authService;

    @MockitoBean
    private JwtService jwtService;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void testRegistrarCliente201() throws Exception {
        RegistrarClienteDto req = RegistrarClienteDto.builder()
                .email("juan.perez@example.com")
                .password("Abcdef12!")
                .nombre("Juan")
                .apellido("Pérez")
                .fechaNacimiento(LocalDate.of(1990, 5, 20))
                .documento("12345678")
                .tipoDocumento(TipoDocumento.CEDULA)
                .situacionLaboral(TipoCategoriaCliente.ESTUDIANTE)
                .build();

        doNothing().when(authService).registrarCliente(any(RegistrarClienteDto.class));

        mockMvc.perform(post("/auth/registrar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data").doesNotExist())
                .andExpect(jsonPath("$.message")
                        .value("Registro exitoso. Revisa tu correo para verificar tu cuenta."));

        verify(authService).registrarCliente(eq(req));
    }

    @Test
    void testLoginWeb200ConToken() throws Exception {
        LoginRequestDto req = LoginRequestDto.builder()
                .email("user@example.com")
                .password("Abcdef12!#")
                .build();

        String fakeToken = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9...";
        when(authService.login(any(LoginRequestDto.class))).thenReturn(fakeToken);

        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.token").value(fakeToken))
                .andExpect(jsonPath("$.message").value("Login exitoso"));

        verify(authService).login(eq(req));
    }

    @Test
    void testLoginMobile200ConToken() throws Exception {
        LoginRequestMobileDto req = LoginRequestMobileDto.builder()
                .email("mobile.user@example.com")
                .password("Abcdef12")
                .deviceToken("device-12345")
                .build();

        String fakeToken = "fake.jwt.token.mobile";
        when(authService.loginMobile(any(LoginRequestMobileDto.class))).thenReturn(fakeToken);

            mockMvc.perform(post("/auth/login-mobile")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.token").value(fakeToken))
                .andExpect(jsonPath("$.message").value("Login exitoso"));

        verify(authService).loginMobile(eq(req));
    }

    @Test
    void testVerifyEmailDevuelve200() throws Exception {
        VerifyEmailRequestDto req = VerifyEmailRequestDto.builder()
                .email("mobile.user@example.com")
                .verificationCode("valid-verification-token")
                .build();

        doNothing().when(authService).verifyEmail(any(VerifyEmailRequestDto.class));

        mockMvc.perform(post("/auth/verify-email")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").doesNotExist())
                .andExpect(jsonPath("$.message")
                        .value("¡Email verificado con éxito! Ya puedes iniciar sesión."));

        verify(authService).verifyEmail(eq(req));
    }

    @Test
    void testForgotPasswordCliente200() throws Exception {
        ForgotPasswordRequestDto req = ForgotPasswordRequestDto.builder()
                .email("cliente@example.com")
                .build();

        doNothing().when(authService).solicitarResetPasswordCliente(eq(req.getEmail()));

        mockMvc.perform(post("/auth/cliente/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").doesNotExist())
                .andExpect(jsonPath("$.message")
                        .value("Si el correo existe y la cuenta está activa, se ha enviado el código de recuperación."));

        verify(authService).solicitarResetPasswordCliente(eq(req.getEmail()));
    }

    @Test
    void testResendVerification200() throws Exception {
        ForgotPasswordRequestDto req = ForgotPasswordRequestDto.builder()
                .email("cliente@example.com")
                .build();

        doNothing().when(authService).resendVerificationEmail(eq(req.getEmail()));

        mockMvc.perform(post("/auth/resend-verification")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").doesNotExist())
                .andExpect(jsonPath("$.message")
                        .value("Código de verificación enviado a su correo electrónico."));

        verify(authService).resendVerificationEmail(eq(req.getEmail()));
    }

    @Test
    void testVerifyResetCodeDevuelve200() throws Exception {
        VerifyResetCodeRequestDto req = VerifyResetCodeRequestDto.builder()
                .email("juan.perez@example.com")
                .verificationCode("ABC123")
                .build();

        doNothing().when(authService).verifyResetCode(eq(req));

        mockMvc.perform(post("/auth/verify-reset-code")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").doesNotExist())
                .andExpect(jsonPath("$.message")
                        .value("Código válido. Ya puedes ingresar tu nueva contraseña."));

        verify(authService).verifyResetCode(eq(req));
    }

    @Test
    void testResetPasswordDevuelve200() throws Exception {
        ResetPasswordRequestDto req = ResetPasswordRequestDto.builder()
                .email("juan.perez@example.com")
                .verificationCode("ABC123")
                .newPassword("NuevaClave1!#")
                .confirmPassword("NuevaClave1!#")
                .build();

        doNothing().when(authService).resetearPassword(eq(req));

        mockMvc.perform(post("/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").doesNotExist())
                .andExpect(jsonPath("$.message")
                        .value("Contraseña restablecida con éxito. Ya puedes iniciar sesión con tu nueva contraseña."));

        verify(authService).resetearPassword(eq(req));
    }

    @Test
    void testForgotPassword200() throws Exception {
        ForgotPasswordRequestDto req = ForgotPasswordRequestDto.builder()
                .email("usuario@example.com")
                .build();

        doNothing().when(authService).solicitarResetPassword(eq("usuario@example.com"));

        mockMvc.perform(post("/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").doesNotExist())
                .andExpect(jsonPath("$.message")
                        .value("Código de recuperación enviado a su correo electrónico."));

        verify(authService).solicitarResetPassword("usuario@example.com");
    }
}
