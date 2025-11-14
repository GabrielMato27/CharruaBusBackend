package proyecto2025.charruabus.Controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.stripe.model.Event;
import com.stripe.model.checkout.Session;
import com.stripe.net.Webhook;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import proyecto2025.charruabus.Filter.JwtTokenValidatorFilter;
import proyecto2025.charruabus.Service.CompraService;
import proyecto2025.charruabus.Type.TipoEstadoCompra;

import static org.hibernate.validator.internal.metadata.core.ConstraintHelper.PAYLOAD;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = StripeWebhookController.class,
        properties = "stripe.webhook=whsec_test_secret",
        excludeFilters = {@ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = JwtTokenValidatorFilter.class)})
@AutoConfigureMockMvc(addFilters = false)
class StripeWebhookControllerTest {

    private static final String SECRET = "whsec_test_secret";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CompraService compraService;

    @MockitoBean
    private Event eventMock;

    @Autowired
    private ObjectMapper objectMapper;

    private String generateSigHeader() throws Exception {
        long ts = Webhook.Util.getTimeNow();
        String toSign = ts + "." + PAYLOAD;
        String v1 = Webhook.Util.computeHmacSha256(SECRET, toSign);
        return "t=" + ts + ",v1=" + v1;
    }

    private String buildPayload(String type, String sessionId, String paymentIntent) {
        return "{"
                + "\"id\":\"evt_test\","
                + "\"type\":\"" + type + "\","
                + "\"data\":{ \"object\":{ \"id\":\"" + sessionId + "\""
                + (paymentIntent!=null ? ",\"payment_intent\":\"" + paymentIntent + "\"" : "")
                + "}}"
                + "}";
    }

    @Test
    void testHandleStripeWebhookCheckoutSessionCompleted() throws Exception {
        String payload = buildPayload("checkout.session.completed","sess_123","pi_456");
        String sigHeader = generateSigHeader();

        Event event = new Event();
        event.setType("checkout.session.completed");

        Event.Data dataMock = mock(Event.Data.class);
        Session sessionMock = mock(Session.class);
        when(sessionMock.getId()).thenReturn("sess_123");
        when(sessionMock.getPaymentIntent()).thenReturn("pi_456");
        when(dataMock.getObject()).thenReturn(sessionMock);
        event.setData(dataMock);

        try (MockedStatic<Webhook> wh = mockStatic(Webhook.class)) {
            wh.when(() -> Webhook.constructEvent(payload, sigHeader, "whsec_test_secret"))
                    .thenReturn(event);

            mockMvc.perform(post("/webhooks/stripe")
                            .contentType("application/json")
                            .content(payload)
                            .header("Stripe-Signature", sigHeader))
                    .andExpect(status().isOk())
                    .andExpect(content().string("Event received"));

            verify(compraService)
                    .actualizarEstadoYAsientosPorSession("sess_123",
                            TipoEstadoCompra.COMPLETADA,
                            "pi_456");
        }
    }

    @Test
    void testHandleStripeWebhookCheckoutSessionExpired() throws Exception {
        String payload = buildPayload("checkout.session.expired","sess_999",null);
        String sig = generateSigHeader();

        Event fake = new Event();
        fake.setType("checkout.session.expired");
        Event.Data data = mock(Event.Data.class);
        Session sess = mock(Session.class);
        when(sess.getId()).thenReturn("sess_999");
        when(data.getObject()).thenReturn(sess);
        fake.setData(data);

        try (MockedStatic<Webhook> ws = mockStatic(Webhook.class)) {
            ws.when(() -> Webhook.constructEvent(payload, sig, SECRET))
                    .thenReturn(fake);

            mockMvc.perform(post("/webhooks/stripe")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(payload)
                            .header("Stripe-Signature", sig))
                    .andExpect(status().isOk())
                    .andExpect(content().string("Event received"));

            verify(compraService, times(1))
                    .cancelarCompraPorSession(eq("sess_999"));
            verifyNoMoreInteractions(compraService);
        }
    }

    @Test
    void testHandleStripeWebhookUnhandledEvent() throws Exception {
        String sigHeader = generateSigHeader();
        String payload = buildPayload("payment_intent.payment_failed","pi_xyz",null);

        Event fakeEvent = new Event();
        fakeEvent.setType("payment_intent.payment_failed");

        Event.Data dataMock = mock(Event.Data.class);
        Session sessionMock = mock(Session.class);
        when(dataMock.getObject()).thenReturn(sessionMock);
        fakeEvent.setData(dataMock);

        try (MockedStatic<Webhook> ws = mockStatic(Webhook.class)) {
            ws.when(() -> Webhook.constructEvent(payload, sigHeader, SECRET))
                    .thenReturn(fakeEvent);

            mockMvc.perform(post("/webhooks/stripe")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(payload)
                            .header("Stripe-Signature", sigHeader))
                    .andExpect(status().isOk())
                    .andExpect(content().string("Event received"));

            verifyNoInteractions(compraService);
        }
    }

    @Test
    void testHandleStripeWebhookInvalidSignature() throws Exception {
        String payload = "{ \"type\": \"checkout.session.completed\", \"data\": { \"object\": { \"id\": \"sess_12345\" } } }";
        String sigHeader = "invalid_signature";

        mockMvc.perform(post("/webhooks/stripe")
                        .contentType("application/json")
                        .content(payload)
                        .header("Stripe-Signature", sigHeader))
                .andExpect(status().isBadRequest())
                .andExpect(content().string("Webhook signature verification failed"));

        verifyNoInteractions(compraService);
    }
}
