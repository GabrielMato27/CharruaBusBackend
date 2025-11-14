package proyecto2025.charruabus.Controller;

import com.stripe.model.Event;
import com.stripe.model.checkout.Session;
import com.stripe.net.Webhook;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import proyecto2025.charruabus.Service.CompraService;
import proyecto2025.charruabus.Type.TipoEstadoCompra;

import java.io.IOException;
import java.util.logging.Logger;

@Tag(
        name = "Webhooks",
        description = "Recibe eventos de Stripe y actualiza el estado de las compras según el evento."
)
@RestController
@RequiredArgsConstructor
@RequestMapping("/webhooks")
public class StripeWebhookController {

    private static final Logger logger = Logger.getLogger(StripeWebhookController.class.getName());
    private final CompraService compraService;

    @Value("${stripe.webhook}")
    private String secretKey;

    @PostMapping("/stripe")
    @Operation(summary = "Recibir evento de Stripe (webhook)")
    public ResponseEntity<String> handleStripeWebhook(
            @RequestBody String payload,
            @RequestHeader("Stripe-Signature") String sigHeader
    ) throws IOException {
        try {
            Event event = Webhook.constructEvent(payload, sigHeader, secretKey);

            handleEvent(event);

            return ResponseEntity.ok("Event received");
        } catch (Exception e) {
            logger.warning("Webhook signature verification failed: " + e.getMessage());
            return ResponseEntity.status(400).body("Webhook signature verification failed");
        }
    }

    private void handleEvent(Event event) {
        switch (event.getType()) {
            case "checkout.session.completed":
                handleCheckoutSessionCompleted(event);
                break;
            case "checkout.session.expired":
                handleCheckoutSessionExpired(event);
                break;
            default:
                logger.info("Unhandled event type: " + event.getType());
                break;
        }
    }

    private void handleCheckoutSessionCompleted(Event event) {
        logger.info("Checkout session completed.");
        Session session = (Session) event.getData().getObject();
        // Actualiza compra a COMPLETADA y guarda el paymentIntent
        compraService.actualizarEstadoYAsientosPorSession(
                session.getId(),
                TipoEstadoCompra.COMPLETADA,
                session.getPaymentIntent()
        );
    }

    private void handleCheckoutSessionExpired(Event event) {
        logger.info("Checkout session expired.");
        // Aquí se puede actualizar el estado de la donación a "expirado"
        String sessionId = getSessionIdFromEvent(event);
        compraService.cancelarCompraPorSession(sessionId);
    }

    // Obtener el ID de la donación desde los metadatos de la sesión de Stripe
    private String getSessionIdFromEvent(Event event) {
        Session session = (Session) event.getData().getObject();
        return session.getId();
    }

}