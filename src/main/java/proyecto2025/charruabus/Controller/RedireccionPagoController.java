package proyecto2025.charruabus.Controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(
        name = "Redirección de Pago",
        description = "HTMLs intermedios con deep link tras pago exitoso o cancelado para redirección mobile"
)
@RestController
@RequestMapping("/redirect-pago")
public class RedireccionPagoController {

    @Operation(summary = "Página intermedia tras pago exitoso")
    @GetMapping(value = "/exitoso", produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<String> pagoExitoso(@RequestParam("session_id") String sessionId) {
        // Usar la ruta que espera el DeepLinkHandler
        String deepLink = "charruabus://pago/exitoso?session_id=" + sessionId;

        String html = """
            <!DOCTYPE html>
            <html lang="es">
            <head>
                <meta charset="UTF-8">
                <meta name="viewport" content="width=device-width, initial-scale=1.0">
                <title>Pago Exitoso - CharruaBus</title>
                <style>
                    body {
                        font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, Oxygen, Ubuntu, Cantarell, sans-serif;
                        background: linear-gradient(135deg, #10B981, #059669);
                        color: white;
                        text-align: center;
                        padding: 0;
                        margin: 0;
                        min-height: 100vh;
                        display: flex;
                        align-items: center;
                        justify-content: center;
                    }
                    .container {
                        max-width: 400px;
                        background: rgba(255, 255, 255, 0.15);
                        border-radius: 20px;
                        padding: 40px 30px;
                        backdrop-filter: blur(15px);
                        box-shadow: 0 8px 32px rgba(0, 0, 0, 0.1);
                        border: 1px solid rgba(255, 255, 255, 0.2);
                    }
                    .icon { 
                        font-size: 80px; 
                        margin-bottom: 20px;
                        animation: bounce 2s infinite;
                    }
                    @keyframes bounce {
                        0%% { transform: translateY(0); }
                        20%% { transform: translateY(0); }
                        40%% { transform: translateY(-10px); }
                        50%% { transform: translateY(0); }
                        60%% { transform: translateY(-5px); }
                        80%% { transform: translateY(0); }
                        100%% { transform: translateY(0); }
                    }
                    h1 { 
                        margin-bottom: 15px; 
                        font-size: 28px; 
                        font-weight: 700;
                        text-shadow: 0 2px 4px rgba(0, 0, 0, 0.1);
                    }
                    p { 
                        margin-bottom: 30px; 
                        opacity: 0.95; 
                        font-size: 16px;
                        line-height: 1.5;
                    }
                    .button {
                        display: inline-block;
                        background: white;
                        color: #10B981;
                        padding: 15px 30px;
                        border-radius: 12px;
                        text-decoration: none;
                        font-weight: 600;
                        font-size: 16px;
                        margin: 10px;
                        transition: all 0.3s ease;
                        box-shadow: 0 4px 15px rgba(0, 0, 0, 0.1);
                    }
                    .button:hover {
                        transform: translateY(-2px);
                        box-shadow: 0 6px 20px rgba(0, 0, 0, 0.15);
                    }
                    .countdown {
                        font-size: 14px;
                        opacity: 0.8;
                        margin-top: 20px;
                    }
                    .loading-dots {
                        display: inline-block;
                    }
                    .loading-dots span {
                        display: inline-block;
                        animation: loading 1.4s infinite ease-in-out both;
                        font-size: 18px;
                    }
                    .loading-dots span:nth-child(1) { animation-delay: -0.32s; }
                    .loading-dots span:nth-child(2) { animation-delay: -0.16s; }
                    @keyframes loading {
                        0%% { opacity: 0; }
                        40%% { opacity: 1; }
                        80%% { opacity: 0; }
                        100%% { opacity: 0; }
                    }
                </style>
            </head>
            <body>
                <div class="container">
                    <div class="icon">✅</div>
                    <h1>¡Pago Exitoso!</h1>
                    <p>Tu compra se procesó correctamente.<br>Te redirigimos a CharruaBus automáticamente.</p>
                    
                    <a href="%s" class="button" id="openAppBtn">Abrir CharruaBus</a>
                    
                    <div class="countdown">
                        Redirigiendo en <span id="counter">10</span> segundos
                        <div class="loading-dots">
                            <span>.</span><span>.</span><span>.</span>
                        </div>
                    </div>
                </div>

                <script>
                    console.log('✅ Pago exitoso - Intentando abrir app con deep link: %s');
                    
                    const openAppBtn = document.getElementById('openAppBtn');
                    openAppBtn.style.pointerEvents = 'none';
                    openAppBtn.style.opacity = '0.6';

                    setTimeout(() => {
                      openAppBtn.style.pointerEvents = 'auto';
                      openAppBtn.style.opacity = '';
                    }, 2000);

                    let countdown = 10;
                    const counterElement = document.getElementById('counter');
                    const deepLinkUrl = '%s';
                    
                    // Actualizar contador
                    const timer = setInterval(() => {
                        countdown--;
                        if (counterElement) {
                            counterElement.textContent = countdown;
                        }
                        
                        if (countdown <= 0) {
                            clearInterval(timer);
                            openApp();
                        }
                    }, 1000);
                    
                    // Función para abrir la app
                    function openApp() {
                        try {
                            console.log('🚀 Intentando abrir la app...');
                            window.location.href = deepLinkUrl;
                        } catch (e) {
                            console.error('❌ Error abriendo deep link:', e);
                        }
                    }
                    
                    // Permitir click manual en el botón
                    document.getElementById('openAppBtn').addEventListener('click', function(e) {
                        e.preventDefault();
                        clearInterval(timer);
                        openApp();
                    });
                    
                    // Fallback adicional después de 15 segundos
                    setTimeout(() => {
                        try {
                            window.open(deepLinkUrl, '_self');
                        } catch (e) {
                            console.error('❌ Error en fallback:', e);
                        }
                    }, 15000);
                </script>
            </body>
            </html>
            """.formatted(deepLink, deepLink, deepLink);

        return ResponseEntity.ok()
                .contentType(MediaType.TEXT_HTML)
                .body(html);
    }

    @GetMapping(value = "/cancelado", produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<String> pagoCancelado(@RequestParam("session_id") String sessionId) {
        // Usar la ruta que espera el DeepLinkHandler
        String deepLink = "charruabus://pago/cancelado?session_id=" + sessionId;

        String html = """
            <!DOCTYPE html>
            <html lang="es">
            <head>
                <meta charset="UTF-8">
                <meta name="viewport" content="width=device-width, initial-scale=1.0">
                <title>Pago Cancelado - CharruaBus</title>
                <style>
                    body {
                        font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, Oxygen, Ubuntu, Cantarell, sans-serif;
                        background: linear-gradient(135deg, #EF4444, #DC2626);
                        color: white;
                        text-align: center;
                        padding: 0;
                        margin: 0;
                        min-height: 100vh;
                        display: flex;
                        align-items: center;
                        justify-content: center;
                    }
                    .container {
                        max-width: 400px;
                        background: rgba(255, 255, 255, 0.15);
                        border-radius: 20px;
                        padding: 40px 30px;
                        backdrop-filter: blur(15px);
                        box-shadow: 0 8px 32px rgba(0, 0, 0, 0.1);
                        border: 1px solid rgba(255, 255, 255, 0.2);
                    }
                    .icon { 
                        font-size: 80px; 
                        margin-bottom: 20px;
                        animation: shake 1s ease-in-out;
                    }
                    @keyframes shake {
                        0%% { transform: translateX(0); }
                        25%% { transform: translateX(-5px); }
                        75%% { transform: translateX(5px); }
                        100%% { transform: translateX(0); }
                    }
                    h1 { 
                        margin-bottom: 15px; 
                        font-size: 28px; 
                        font-weight: 700;
                        text-shadow: 0 2px 4px rgba(0, 0, 0, 0.1);
                    }
                    p { 
                        margin-bottom: 30px; 
                        opacity: 0.95; 
                        font-size: 16px;
                        line-height: 1.5;
                    }
                    .button {
                        display: inline-block;
                        background: white;
                        color: #EF4444;
                        padding: 15px 30px;
                        border-radius: 12px;
                        text-decoration: none;
                        font-weight: 600;
                        font-size: 16px;
                        margin: 10px;
                        transition: all 0.3s ease;
                        box-shadow: 0 4px 15px rgba(0, 0, 0, 0.1);
                    }
                    .button:hover {
                        transform: translateY(-2px);
                        box-shadow: 0 6px 20px rgba(0, 0, 0, 0.15);
                    }
                    .countdown {
                        font-size: 14px;
                        opacity: 0.8;
                        margin-top: 20px;
                    }
                </style>
            </head>
            <body>
                <div class="container">
                    <div class="icon">❌</div>
                    <h1>Pago Cancelado</h1>
                    <p>El pago fue cancelado.<br>Puedes buscar otro viaje desde la app.</p>
                    
                    <a href="%s" class="button" id="openAppBtn">Volver a la App</a>
                    
                    <div class="countdown">
                        Redirigiendo en <span id="counter">5</span> segundos...
                    </div>
                </div>

                <script>
                    console.log('❌ Pago cancelado - deep link: %s');
                    
                    let countdown = 5;
                    const counterElement = document.getElementById('counter');
                    const deepLinkUrl = '%s';
                    
                    // Actualizar contador
                    const timer = setInterval(() => {
                        countdown--;
                        if (counterElement) {
                            counterElement.textContent = countdown;
                        }
                        
                        if (countdown <= 0) {
                            clearInterval(timer);
                            openApp();
                        }
                    }, 1000);
                    
                    // Función para abrir la app
                    function openApp() {
                        try {
                            console.log('🚀 Intentando abrir la app...');
                            window.location.href = deepLinkUrl;
                        } catch (e) {
                            console.error('❌ Error abriendo deep link:', e);
                        }
                    }
                    
                    // Permitir click manual en el botón
                    document.getElementById('openAppBtn').addEventListener('click', function(e) {
                        e.preventDefault();
                        clearInterval(timer);
                        openApp();
                    });
                    
                    // Fallback adicional
                    setTimeout(() => {
                        try {
                            window.open(deepLinkUrl, '_self');
                        } catch (e) {
                            console.error('❌ Error en fallback:', e);
                        }
                    }, 10000);
                </script>
            </body>
            </html>
            """.formatted(deepLink, deepLink, deepLink);

        return ResponseEntity.ok()
                .contentType(MediaType.TEXT_HTML)
                .body(html);
    }
}