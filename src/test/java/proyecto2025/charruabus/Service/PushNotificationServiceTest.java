package proyecto2025.charruabus.Service;

import com.google.auth.oauth2.AccessToken;
import com.google.auth.oauth2.GoogleCredentials;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.*;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.RestTemplate;

import java.io.FileInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PushNotificationServiceTest {

    @InjectMocks
    private PushNotificationService service;

    @Mock
    private RestTemplate mockRestTemplate;

    @TempDir
    Path tempDir;

    @Spy
    @InjectMocks
    private PushNotificationService spyService;

    @BeforeEach
    void setUp() throws IOException {
        ReflectionTestUtils.setField(service, "restTemplate", mockRestTemplate);
        ReflectionTestUtils.setField(spyService, "restTemplate", mockRestTemplate);

        ReflectionTestUtils.setField(service, "serviceAccountPath", "/ruta/falsa.json");
        ReflectionTestUtils.setField(service, "firebaseProjectId", "mi-proyecto");
        ReflectionTestUtils.setField(spyService, "serviceAccountPath", "/ruta/falsa.json");
        ReflectionTestUtils.setField(spyService, "firebaseProjectId", "mi-proyecto");

        Path fakeJson = tempDir.resolve("fake-service-account.json");
        Files.writeString(
                fakeJson,
                "{}",
                StandardCharsets.UTF_8
        );

        ReflectionTestUtils.setField(service,
                "serviceAccountPath",
                fakeJson.toFile().getAbsolutePath()
        );

        ReflectionTestUtils.setField(service,
                "firebaseProjectId",
                "dummy-project"
        );
    }

    @Test
    void testConstruirMensajeDevuelveEstructuraCorrecta() {
        String token = "tokenFCM";
        String titulo = "Hola";
        String cuerpo = "Mundo";

        Map<String, Object> wrapper = service.construirMensaje(token, titulo, cuerpo);

        assertThat(wrapper)
                .containsKey("message");

        @SuppressWarnings("unchecked")
        Map<String, Object> mensaje = (Map<String, Object>) wrapper.get("message");
        assertThat(mensaje)
                .containsEntry("token", token)
                .containsKey("notification");

        @SuppressWarnings("unchecked")
        Map<String, Object> notificacion = (Map<String, Object>) mensaje.get("notification");
        assertThat(notificacion)
                .containsEntry("title", titulo)
                .containsEntry("body", cuerpo);
    }

    @Test
    void testEnviarNotificacionHacePostConCabecerasYBody() throws IOException {
        doReturn("ACCESS_TOKEN_FALSO")
                .when(spyService).generarAccessToken();

        ResponseEntity<String> fakeResponse = ResponseEntity
                .status(HttpStatus.OK)
                .body("{\"success\":true}");
        when(mockRestTemplate.postForEntity(
                anyString(),
                any(HttpEntity.class),
                eq(String.class))
        ).thenReturn(fakeResponse);

        spyService.enviarNotificacion("tok", "T", "C");

        String expectedUrl = "https://fcm.googleapis.com/v1/projects/mi-proyecto/messages:send";
        ArgumentCaptor<String> urlCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<HttpEntity<Map<String, Object>>> entityCaptor = ArgumentCaptor.forClass(HttpEntity.class);
        verify(mockRestTemplate).postForEntity(
                urlCaptor.capture(),
                entityCaptor.capture(),
                eq(String.class)
        );
        assertThat(urlCaptor.getValue()).isEqualTo(expectedUrl);

        HttpHeaders headers = entityCaptor.getValue().getHeaders();
        assertThat(headers.getContentType()).isEqualTo(MediaType.APPLICATION_JSON);
        assertThat(headers.getFirst(HttpHeaders.AUTHORIZATION))
                .isEqualTo("Bearer ACCESS_TOKEN_FALSO");

        @SuppressWarnings("unchecked")
        Map<String, Object> body = entityCaptor.getValue().getBody();
        assertThat(body).isEqualTo(service.construirMensaje("tok", "T", "C"));
    }

    @Test
    void testGenerarAccessTokenDevuelveTokenValue() throws IOException {
        GoogleCredentials mockCred = mock(GoogleCredentials.class);
        doNothing().when(mockCred).refreshIfExpired();

        AccessToken fakeToken = new AccessToken("XYZ123", /*expirationTime=*/null);
        when(mockCred.getAccessToken()).thenReturn(fakeToken);

        when(mockCred.createScoped(any(List.class))).thenReturn(mockCred);

        try (MockedStatic<GoogleCredentials> gcs = mockStatic(GoogleCredentials.class)) {
            gcs.when(() -> GoogleCredentials.fromStream(any(FileInputStream.class)))
                    .thenReturn(mockCred);

            String tokenValue = ReflectionTestUtils.invokeMethod(
                    service, "generarAccessToken"
            );

            assertThat(tokenValue).isEqualTo("XYZ123");
            verify(mockCred).createScoped(List.of("https://www.googleapis.com/auth/firebase.messaging"));
            verify(mockCred).refreshIfExpired();
        }
    }
}
