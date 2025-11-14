package proyecto2025.charruabus.Service;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import proyecto2025.charruabus.Model.Cliente;
import proyecto2025.charruabus.Model.Token;
import proyecto2025.charruabus.Model.Usuario;
import proyecto2025.charruabus.Repository.TokenRepository;
import proyecto2025.charruabus.Type.TipoDispositivo;
import proyecto2025.charruabus.Type.TipoRol;

import javax.crypto.SecretKey;
import java.util.Base64;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JwtServiceTest {

    @Mock
    private TokenRepository tokenRepository;

    @Spy
    @InjectMocks
    private JwtService jwtService;

    private Usuario usuario;
    private String secretBase64;

    @BeforeEach
    void setUp() {
        usuario = Cliente.builder()
                .id(123L)
                .email("john.doe@mail.com")
                .nombre("John")
                .apellido("Doe")
                .rol(TipoRol.CLIENTE)
                .build();

        SecretKey key = Keys.secretKeyFor(SignatureAlgorithm.HS256);
        secretBase64 = Base64.getUrlEncoder().withoutPadding().encodeToString(key.getEncoded());

        ReflectionTestUtils.setField(jwtService, "secretKey", secretBase64);
        ReflectionTestUtils.setField(jwtService, "jwtExpiration", 3600_000L);
        ReflectionTestUtils.setField(jwtService, "jwtRefreshTokenExpiration", 86_400_000L);
    }

    @Test
    void testGenerarTokenYExtraerClaims() {
        String token = jwtService.generateToken(usuario, TipoDispositivo.MOBILE);

        assertThat(jwtService.extractUsername(token)).isEqualTo(usuario.getUsername());
        assertThat(jwtService.extractId(token)).isEqualTo(usuario.getId());
        assertThat(jwtService.extractDevice(token)).isEqualTo(TipoDispositivo.MOBILE.name());
    }

    @Test
    void testExtractIdLong() {
        String token = jwtService.generateToken(usuario, TipoDispositivo.MOBILE);

        Claims claimsMock = mock(Claims.class);
        when(claimsMock.get("id")).thenReturn(123L);
        when(jwtService.extractAllClaims(token)).thenReturn(claimsMock);

        Long id = jwtService.extractId(token);
        assertEquals(Long.valueOf(123), id);
    }

    @Test
    void testExtractIdInteger() {
        String token = jwtService.generateToken(usuario, TipoDispositivo.MOBILE);

        Claims claimsMock = mock(Claims.class);
        when(claimsMock.get("id")).thenReturn(123);
        when(jwtService.extractAllClaims(token)).thenReturn(claimsMock);

        Long id = jwtService.extractId(token);
        assertEquals(Long.valueOf(123), id);
    }

    @Test
    void testExtractIdString() {
        String token = jwtService.generateToken(usuario, TipoDispositivo.MOBILE);

        Claims claimsMock = mock(Claims.class);
        when(claimsMock.get("id")).thenReturn("123");
        when(jwtService.extractAllClaims(token)).thenReturn(claimsMock);

        Long id = jwtService.extractId(token);
        assertEquals(Long.valueOf(123), id);
    }

    @Test
    void testExtractIdTipoInvalido() {
        String token = jwtService.generateToken(usuario, TipoDispositivo.MOBILE);

        Claims claimsMock = mock(Claims.class);
        when(claimsMock.get("id")).thenReturn(12.34);
        when(jwtService.extractAllClaims(token)).thenReturn(claimsMock);

        assertThrows(IllegalArgumentException.class, () -> {
            jwtService.extractId(token);
        });
    }

    @Test
    void testIsValidRetornaTrueCuandoNoExpiradoYNoRevocado() {
        String token = jwtService.generateToken(usuario, TipoDispositivo.WEB);

        Token stored = mock(Token.class);
        when(stored.isRevocado()).thenReturn(false);
        when(tokenRepository.findByToken(token)).thenReturn(Optional.of(stored));

        assertThat(jwtService.isValid(token, usuario)).isTrue();
    }

    @Test
    void testIsValidRetornaFalseCuandoEstaRevocado() {
        String token = jwtService.generateToken(usuario, TipoDispositivo.WEB);

        Token stored = mock(Token.class);
        when(stored.isRevocado()).thenReturn(true);
        when(tokenRepository.findByToken(token)).thenReturn(Optional.of(stored));

        assertThat(jwtService.isValid(token, usuario)).isFalse();
    }

    @Test
    void testIsValidRetornaFalseCuandoEstaExpirado() throws InterruptedException {
        ReflectionTestUtils.setField(jwtService, "jwtExpiration", 1L);
        String token = jwtService.generateToken(usuario, TipoDispositivo.WEB);

        Thread.sleep(5);

        assertThatThrownBy(() -> jwtService.isValid(token, usuario))
                .isInstanceOf(ExpiredJwtException.class)
                .hasMessageContaining("JWT expired");
    }

    @Test
    void testIsValidGeneralRetornaTrueSinPrefijoYNoRevocado() {
        String raw = jwtService.generateRefreshToken(usuario, TipoDispositivo.WEB);
        String bearer = "Bearer " + raw;

        Token stored = mock(Token.class);
        when(stored.isRevocado()).thenReturn(false);
        when(tokenRepository.findByToken(raw)).thenReturn(Optional.of(stored));

        assertThat(jwtService.isValidGeneral(bearer)).isTrue();
    }

    @Test
    void testIsValidGeneralRetornaFalseSinPrefijoCuandoRevocado() {
        String raw = jwtService.generateRefreshToken(usuario, TipoDispositivo.WEB);
        String bearer = "Bearer " + raw;

        Token stored = mock(Token.class);
        when(stored.isRevocado()).thenReturn(true);
        when(tokenRepository.findByToken(raw)).thenReturn(Optional.of(stored));

        assertThat(jwtService.isValidGeneral(bearer)).isFalse();
    }

    @Test
    void testGenerateRefreshTokenNoIgualAccessToken() {
        String access = jwtService.generateToken(usuario, TipoDispositivo.WEB);
        String refresh = jwtService.generateRefreshToken(usuario, TipoDispositivo.WEB);
        assertThat(refresh).isNotEqualTo(access);
    }
}
