package proyecto2025.charruabus.Service;

import com.google.auth.oauth2.GoogleCredentials;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.io.FileInputStream;
import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RequiredArgsConstructor
@Service
public class PushNotificationService {

    private final RestTemplate restTemplate = new RestTemplate();

    @Value("${firebase.service-account.path}")
    private String serviceAccountPath;

    @Value("${firebase.project-id}")
    private String firebaseProjectId;

    public void enviarNotificacion(String tokenFcm, String titulo, String cuerpo) throws IOException {
        // Obtener un token de acceso de Firebase usando el service account
        String accessToken = generarAccessToken();

        // Construir el JSON que espera la API FCM v1
        Map<String, Object> mensaje = construirMensaje(tokenFcm, titulo, cuerpo);

        // Preparar el header con Authorization
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setBearerAuth(accessToken);

        HttpEntity<Map<String, Object>> entity = new HttpEntity<>(mensaje, headers);

        // Hacer POST a la URL de FCM v1
        String url = "https://fcm.googleapis.com/v1/projects/" + firebaseProjectId + "/messages:send";
        ResponseEntity<String> response = restTemplate.postForEntity(url, entity, String.class);

        System.out.println("FCM Respuesta: " + response.getStatusCode() + " - " + response.getBody());
    }

//    protected String generarAccessToken() throws IOException {
//        GoogleCredentials credentials = GoogleCredentials
//                .fromStream(new FileInputStream(serviceAccountPath))
//                .createScoped(List.of("https://www.googleapis.com/auth/firebase.messaging"));
//        credentials.refreshIfExpired();
//        return credentials.getAccessToken().getTokenValue();
//    }

    protected String generarAccessToken() throws IOException {
        try (FileInputStream fis = new FileInputStream(serviceAccountPath)) {
            GoogleCredentials credentials = GoogleCredentials
                    .fromStream(fis)
                    .createScoped(List.of("https://www.googleapis.com/auth/firebase.messaging"));
            credentials.refreshIfExpired();
            return credentials.getAccessToken().getTokenValue();
        }
    }

    protected Map<String, Object> construirMensaje(String token, String titulo, String cuerpo) {
        Map<String, Object> notificacion = new HashMap<>();
        notificacion.put("title", titulo);
        notificacion.put("body", cuerpo);

        Map<String, Object> mensaje = new HashMap<>();
        mensaje.put("token", token);
        mensaje.put("notification", notificacion);

        Map<String, Object> wrapper = new HashMap<>();
        wrapper.put("message", mensaje);

        return wrapper;
    }
}
