package proyecto2025.charruabus.Service;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.Appender;
import jakarta.mail.MessagingException;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.LoggerFactory;
import proyecto2025.charruabus.Model.*;
import proyecto2025.charruabus.Repository.CompraRepository;
import proyecto2025.charruabus.Repository.TokenMobileAppRepository;
import proyecto2025.charruabus.Type.TipoCancelacionCompra;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NotificacionServiceTest {

    @Mock
    EmailService emailService;

    @Mock
    PushNotificationService pushNotificationService;

    @Mock
    CompraRepository compraRepository;

    @Mock
    TokenMobileAppRepository tokenMobileAppRepository;

    @InjectMocks
    NotificacionService notificacionService;

    private Cliente cliente;
    private Compra compra;
    private Pasaje pasaje;

    @BeforeEach
    void setup() {
        cliente = Cliente.builder()
                .id(42L)
                .nombre("Juan")
                .apellido("Perez")
                .email("juan.perez@example.com")
                .build();
        compra = Compra.builder()
                .id(99L)
                .cliente(cliente)
                .build();
        Viaje viaje = Viaje.builder()
                .id(7L)
                .fechaHoraSalida(java.time.LocalDateTime.of(2025,1,1,10,0))
                .build();
        Asiento asiento = Asiento.builder().id(5L).numero(12).omnibus(Omnibus.builder().id(3L).build()).build();
        MovimientoOmnibus mov = null;
        ViajeAsiento viajeAsiento = ViajeAsiento.builder()
                .viaje(viaje)
                .asiento(asiento)
                .estado(null)
                .build();
        Parada origen = Parada.builder().localidad(Localidad.builder().departamento(proyecto2025.charruabus.Type.TipoDepartamento.MONTEVIDEO).nombre("Centro").build()).build();
        Parada destino = Parada.builder().localidad(Localidad.builder().departamento(proyecto2025.charruabus.Type.TipoDepartamento.CANELONES).nombre("Costa").build()).build();
        pasaje = Pasaje.builder()
                .id(77L)
                .compra(compra)
                .viajeAsiento(viajeAsiento)
                .paradaOrigen(origen)
                .paradaDestino(destino)
                .build();
    }

    @Test
    void testEnviarTicketAsyncConAdjunto() throws Exception {
        byte[] pdf = new byte[]{1,2,3};
        notificacionService.enviarTicketAsync(pdf, compra.getId(), cliente);

        verify(emailService, times(1)).sendEmailWithAttachment(
                eq(cliente.getEmail()),
                contains("Confirmación de Compra #99"),
                contains("Hola <b>Juan Perez</b>"),
                same(pdf),
                eq("ticket-99.pdf")
        );
    }

    @Test
    void testEnviarNotificacionPushAsyncFiltraTokensInvalidos() throws IOException {
        when(compraRepository.findById(99L)).thenReturn(Optional.of(compra));
        TokenMobileApp good = new TokenMobileApp(1L, "token1", cliente);
        TokenMobileApp blank = new TokenMobileApp(2L, "", cliente);
        TokenMobileApp nullTok = new TokenMobileApp(3L, null, cliente);
        when(tokenMobileAppRepository.findByClienteId(cliente.getId()))
                .thenReturn(List.of(good, blank, nullTok));

        notificacionService.enviarNotificacionPushAsync(99L, "Titulo", "Cuerpo");

        verify(pushNotificationService).enviarNotificacion("token1", "Titulo", "Cuerpo");
        verify(pushNotificationService, never()).enviarNotificacion("", "Titulo", "Cuerpo");
        verify(pushNotificationService, never()).enviarNotificacion(null, "Titulo", "Cuerpo");
    }

    @Test
    void testEnviarNotificacionPushAsyncCompraNoEncontradaLanzaException() {
        when(compraRepository.findById(100L)).thenReturn(Optional.empty());

        assertThrows(EntityNotFoundException.class, () ->
                notificacionService.enviarNotificacionPushAsync(100L, "T","C"));
    }

    @Test
    void testSendVerificationEmailAsync() throws Exception {
        Usuario user = Cliente.builder().nombre("Ana").apellido("Lopez").email("ana@example.com").build();
        String token = "ABC123";

        notificacionService.sendVerificationEmailAsync(user, token);

        verify(emailService).sendEmail(
                eq(user.getEmail()),
                contains("Verificacion de cuenta"),
                contains(token)
        );
    }

    @Test
    void testSendCompraCanceladaEmailAutomatico() throws Exception {
        Usuario user = Cliente.builder().nombre("Luis").apellido("Suarez").email("luis@example.com").build();
        Compra comp = Compra.builder().id(55L).build();

        notificacionService.sendCompraCanceladaEmail(cliente, comp, TipoCancelacionCompra.AUTOMATICA);
        verify(emailService).sendEmail(
                eq(cliente.getEmail()),
                contains("Compra Cancelada"),
                contains("ha sido cancelada automáticamente")
        );
    }

    @Test
    @DisplayName("testSendCompraCanceladaEmailManual")
    void testSendCompraCanceladaEmailManual() throws Exception {
        Usuario user = Cliente.builder().nombre("Luis").apellido("Suarez").email("luis@example.com").build();
        Compra comp = Compra.builder().id(56L).build();

        notificacionService.sendCompraCanceladaEmail(cliente, comp, TipoCancelacionCompra.MANUAL);
        verify(emailService).sendEmail(
                eq(cliente.getEmail()),
                contains("Compra Cancelada"),
                contains("La sesión de pago ha sido cancelada y los asientos asociados han sido liberados.")
        );
    }

    @Test
    void testSendResetPasswordEmailAsync() throws Exception {
        Usuario user = Cliente.builder().nombre("Eva").apellido("Martinez").email("eva@example.com").build();
        String token = "XYZ789";

        notificacionService.sendResetPasswordEmailAsync(user, token);
        verify(emailService).sendEmail(
                eq(user.getEmail()),
                contains("Recuperación de contraseña"),
                contains(token)
        );
    }

    @Test
    void testSendReminderViajeAsync() throws Exception {
        List<Pasaje> lista = List.of(pasaje);
        notificacionService.sendReminderViajeAsync(compra, lista);
        verify(emailService).sendEmail(
                eq(cliente.getEmail()),
                contains("Recordatorio: Tu viaje está por comenzar"),
                contains("Tu viaje de <b>MONTEVIDEO - Centro</b> a <b>CANELONES - Costa</b> sale")
        );
    }

    @Test
    void testSendReasignacionCompraEmailAsync() throws Exception {
        List<Pasaje> lista = List.of(pasaje);
        notificacionService.sendReasignacionCompraEmailAsync(compra, lista);
        verify(emailService).sendEmail(
                eq(cliente.getEmail()),
                contains("Reasignación de asientos"),
                contains("han sido reasignados")
        );
    }

    @Test
    void testSendCompraReembolsada() throws Exception {
        BigDecimal monto = new BigDecimal("123.45");
        notificacionService.sendCompraReembolsadaEmail(cliente, compra, monto);
        verify(emailService).sendEmail(
                eq(cliente.getEmail()),
                contains("ha sido reembolsada"),
                contains(monto.setScale(2, BigDecimal.ROUND_HALF_UP).toPlainString())
        );
    }

    @Test
    void testSendPasajeReembolsado() throws Exception {
        BigDecimal monto = new BigDecimal("67.89");
        notificacionService.sendPasajeReembolsadoEmail(cliente, pasaje, monto);
        verify(emailService).sendEmail(
                eq(cliente.getEmail()),
                contains("Reembolso de tu pasaje"),
                contains(monto.setScale(2, BigDecimal.ROUND_HALF_UP).toPlainString())
        );
    }

    @Test
    void testSendCompraCanceladaEmailAutomaticaLogueaError() throws Exception {
        doThrow(new MessagingException("smtp error"))
                .when(emailService)
                .sendEmail(eq(cliente.getEmail()), anyString(), anyString());

        @SuppressWarnings("unchecked")
        Appender<ILoggingEvent> mockAppender = mock(Appender.class);
        Logger lbLogger = (Logger) LoggerFactory.getLogger(NotificacionService.class);
        lbLogger.detachAndStopAllAppenders();
        lbLogger.addAppender(mockAppender);

        notificacionService.sendCompraCanceladaEmail(cliente, compra, TipoCancelacionCompra.AUTOMATICA);

        ArgumentCaptor<ILoggingEvent> captor = ArgumentCaptor.forClass(ILoggingEvent.class);
        verify(mockAppender).doAppend(captor.capture());
        ILoggingEvent logEvent = captor.getValue();

        assertEquals(ch.qos.logback.classic.Level.ERROR, logEvent.getLevel());
        assertTrue(logEvent.getFormattedMessage().contains("Error enviando e-mail de cancelación de compra 99"));

        lbLogger.detachAppender(mockAppender);
    }

    @Test
    void testSendCompraCanceladaEmailManualLogueaError() throws Exception {
        doThrow(new MessagingException("smtp error"))
                .when(emailService)
                .sendEmail(eq(cliente.getEmail()), anyString(), anyString());

        @SuppressWarnings("unchecked")
        Appender<ILoggingEvent> mockAppender = mock(Appender.class);
        Logger lbLogger = (Logger) LoggerFactory.getLogger(NotificacionService.class);
        lbLogger.detachAndStopAllAppenders();
        lbLogger.addAppender(mockAppender);

        notificacionService.sendCompraCanceladaEmail(cliente, compra, TipoCancelacionCompra.MANUAL);

        ArgumentCaptor<ILoggingEvent> captor = ArgumentCaptor.forClass(ILoggingEvent.class);
        verify(mockAppender).doAppend(captor.capture());
        ILoggingEvent logEvent = captor.getValue();

        assertEquals(ch.qos.logback.classic.Level.ERROR, logEvent.getLevel());
        assertTrue(logEvent.getFormattedMessage().contains("Error enviando e-mail de cancelación de compra 99"));

        lbLogger.detachAppender(mockAppender);
    }

    @Test
    void testEnviarTicketAsyncLogErrorAlFallarEmail() throws Exception {
       doThrow(new MessagingException("smtp fail"))
                .when(emailService)
                .sendEmailWithAttachment(
                        anyString(), anyString(), anyString(), any(), anyString()
                );

        @SuppressWarnings("unchecked")
        Appender<ILoggingEvent> mockAppender = mock(Appender.class);
        Logger lbLogger = (Logger) LoggerFactory.getLogger(NotificacionService.class);
        lbLogger.detachAndStopAllAppenders();
        lbLogger.addAppender(mockAppender);

        byte[] pdf = new byte[]{1,2,3};
        Long compraId = 99L;

        notificacionService.enviarTicketAsync(pdf, compraId, cliente);

        ArgumentCaptor<ILoggingEvent> captor = ArgumentCaptor.forClass(ILoggingEvent.class);
        verify(mockAppender).doAppend(captor.capture());
        ILoggingEvent logEvent = captor.getValue();

        assertEquals(ch.qos.logback.classic.Level.ERROR, logEvent.getLevel());

        assertTrue(logEvent.getFormattedMessage().contains("Error enviando e-mail confirmación compra " + compraId));
        lbLogger.detachAppender(mockAppender);
    }

    @Test
    void testSendVerificationEmailAsyncLogErrorAlFallarEmail() throws Exception {
        doThrow(new MessagingException("smtp fail"))
                .when(emailService)
                .sendEmail(anyString(), anyString(), anyString());

        @SuppressWarnings("unchecked")
        Appender<ILoggingEvent> mockAppender = mock(Appender.class);
        Logger lbLogger = (Logger) LoggerFactory.getLogger(NotificacionService.class);
        lbLogger.detachAndStopAllAppenders();
        lbLogger.addAppender(mockAppender);

        String token = "ABC123";
        notificacionService.sendVerificationEmailAsync(cliente, token);

        ArgumentCaptor<ILoggingEvent> captor = ArgumentCaptor.forClass(ILoggingEvent.class);
        verify(mockAppender, atLeastOnce()).doAppend(captor.capture());

        ILoggingEvent evt = captor.getValue();
        assertEquals(Level.ERROR, evt.getLevel());
        assertTrue(evt.getFormattedMessage()
                .contains("Error enviando e-mail de verificación " + cliente.getEmail()));
        lbLogger.detachAppender(mockAppender);
    }

    @Test
    void testResetPasswordEmailAsyncLogErrorAlFallarEmail() throws Exception {
        doThrow(new MessagingException("smtp fail"))
                .when(emailService)
                .sendEmail(anyString(), anyString(), anyString());

        @SuppressWarnings("unchecked")
        Appender<ILoggingEvent> mockAppender = mock(Appender.class);
        Logger lbLogger = (Logger) LoggerFactory.getLogger(NotificacionService.class);
        lbLogger.detachAndStopAllAppenders();
        lbLogger.addAppender(mockAppender);

        String token = "ABC123";
        notificacionService.sendResetPasswordEmailAsync(cliente, token);

        ArgumentCaptor<ILoggingEvent> captor = ArgumentCaptor.forClass(ILoggingEvent.class);
        verify(mockAppender, atLeastOnce()).doAppend(captor.capture());

        ILoggingEvent evt = captor.getValue();
        assertEquals(Level.ERROR, evt.getLevel());
        assertTrue(evt.getFormattedMessage()
                .contains("Error enviando e-mail de reseteo de password " + cliente.getEmail()));
        lbLogger.detachAppender(mockAppender);
    }

    @Test
    void testSendReminderViajeAsyncLogErrorAlFallarEmail() throws Exception {
        doThrow(new MessagingException("smtp fail"))
                .when(emailService)
                .sendEmail(anyString(), anyString(), anyString());

        @SuppressWarnings("unchecked")
        Appender<ILoggingEvent> mockAppender = mock(Appender.class);
        Logger lbLogger = (Logger) LoggerFactory.getLogger(NotificacionService.class);
        lbLogger.detachAndStopAllAppenders();
        lbLogger.addAppender(mockAppender);

        List<Pasaje> lista = List.of(pasaje);
        notificacionService.sendReminderViajeAsync(compra, lista);

        ArgumentCaptor<ILoggingEvent> captor = ArgumentCaptor.forClass(ILoggingEvent.class);
        verify(mockAppender, atLeastOnce()).doAppend(captor.capture());

        ILoggingEvent evt = captor.getValue();
        assertEquals(Level.ERROR, evt.getLevel());
        assertTrue(evt.getFormattedMessage()
                .contains("Error enviando recordatorio por e-mail para compra " + compra.getId()));
        lbLogger.detachAppender(mockAppender);
    }

    @Test
    void testSendReasignacionCompraEmailAsyncLogErrorAlFallarEmail() throws Exception {
        doThrow(new MessagingException("smtp fail"))
                .when(emailService)
                .sendEmail(anyString(), anyString(), anyString());

        @SuppressWarnings("unchecked")
        Appender<ILoggingEvent> mockAppender = mock(Appender.class);
        Logger lbLogger = (Logger) LoggerFactory.getLogger(NotificacionService.class);
        lbLogger.detachAndStopAllAppenders();
        lbLogger.addAppender(mockAppender);

        List<Pasaje> lista = List.of(pasaje);
        notificacionService.sendReasignacionCompraEmailAsync(compra, lista);

        ArgumentCaptor<ILoggingEvent> captor = ArgumentCaptor.forClass(ILoggingEvent.class);
        verify(mockAppender, atLeastOnce()).doAppend(captor.capture());

        ILoggingEvent evt = captor.getValue();
        assertEquals(Level.ERROR, evt.getLevel());
        assertTrue(evt.getFormattedMessage()
                .contains("Error enviando email de reasignación para compra " + compra.getId()));
        lbLogger.detachAppender(mockAppender);
    }

    @Test
    void testSendCompraReembolsadaEmailLogErrorAlFallarEmail() throws Exception {
        doThrow(new MessagingException("smtp fail"))
                .when(emailService)
                .sendEmail(anyString(), anyString(), anyString());

        @SuppressWarnings("unchecked")
        Appender<ILoggingEvent> mockAppender = mock(Appender.class);
        Logger lbLogger = (Logger) LoggerFactory.getLogger(NotificacionService.class);
        lbLogger.detachAndStopAllAppenders();
        lbLogger.addAppender(mockAppender);

        notificacionService.sendCompraReembolsadaEmail(cliente, compra, BigDecimal.TEN);

        ArgumentCaptor<ILoggingEvent> captor = ArgumentCaptor.forClass(ILoggingEvent.class);
        verify(mockAppender, atLeastOnce()).doAppend(captor.capture());

        ILoggingEvent evt = captor.getValue();
        assertEquals(Level.ERROR, evt.getLevel());
        assertTrue(evt.getFormattedMessage()
                .contains("Error enviando email de reembolso para compra " + compra.getId()));
        lbLogger.detachAppender(mockAppender);
    }

    @Test
    void testSendPasajeReembolsadoEmailLogErrorAlFallarEmail() throws Exception {
        doThrow(new MessagingException("smtp fail"))
                .when(emailService)
                .sendEmail(anyString(), anyString(), anyString());

        @SuppressWarnings("unchecked")
        Appender<ILoggingEvent> mockAppender = mock(Appender.class);
        Logger lbLogger = (Logger) LoggerFactory.getLogger(NotificacionService.class);
        lbLogger.detachAndStopAllAppenders();
        lbLogger.addAppender(mockAppender);

        notificacionService.sendPasajeReembolsadoEmail(cliente, pasaje, BigDecimal.valueOf(5));

        ArgumentCaptor<ILoggingEvent> captor = ArgumentCaptor.forClass(ILoggingEvent.class);
        verify(mockAppender, atLeastOnce()).doAppend(captor.capture());

        ILoggingEvent evt = captor.getValue();
        assertEquals(Level.ERROR, evt.getLevel());
        assertTrue(evt.getFormattedMessage()
                .contains("Error enviando email de reembolso para pasaje " + pasaje.getId()));

        lbLogger.detachAppender(mockAppender);
    }

    @Test
    void testEnviarNotificacionPushAsyncLogErrorAlFallar() throws IOException {
        TokenMobileApp badToken = new TokenMobileApp();
        badToken.setToken("bad-token");

        when(compraRepository.findById(99L)).thenReturn(Optional.of(compra));
        when(tokenMobileAppRepository.findByClienteId(cliente.getId()))
                .thenReturn(List.of(badToken));

        doThrow(new RuntimeException("push fail"))
                .when(pushNotificationService).enviarNotificacion("bad-token", "T", "C");

        @SuppressWarnings("unchecked")
        Appender<ILoggingEvent> mockAppender = mock(Appender.class);
        Logger lbLogger = (Logger) LoggerFactory.getLogger(NotificacionService.class);
        lbLogger.detachAndStopAllAppenders();
        lbLogger.addAppender(mockAppender);

        notificacionService.enviarNotificacionPushAsync(99L, "T", "C");

        verify(pushNotificationService).enviarNotificacion("bad-token", "T", "C");

        ArgumentCaptor<ILoggingEvent> captor = ArgumentCaptor.forClass(ILoggingEvent.class);
        verify(mockAppender, atLeast(1)).doAppend(captor.capture());

        List<ILoggingEvent> events = captor.getAllValues();

        assertTrue(events.stream().anyMatch(
                e -> e.getLevel() == Level.ERROR
                        && e.getFormattedMessage().contains("Error enviando push al token bad-token para compra 99")
        ));
        lbLogger.detachAppender(mockAppender);
    }
}
