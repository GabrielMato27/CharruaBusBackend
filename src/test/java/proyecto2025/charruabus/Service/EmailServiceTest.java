package proyecto2025.charruabus.Service;

import jakarta.activation.DataHandler;
import jakarta.mail.BodyPart;
import jakarta.mail.Session;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.internet.MimeMultipart;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.javamail.JavaMailSender;

import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EmailServiceTest {

    @Mock
    private JavaMailSender mailSender;

    @InjectMocks
    private EmailService service;

    private MimeMessage mimeMessage;

    @BeforeEach
    void setUp() {
        mimeMessage = new MimeMessage(Session.getDefaultInstance(new Properties()));
        when(mailSender.createMimeMessage()).thenReturn(mimeMessage);
    }

    @Test
    void testEnviarEmailSinAdjuntoEnvíaMensaje() throws Exception {
        service.sendEmail("destino@example.com", "Asunto de prueba", "<p>Contenido HTML</p>");

        verify(mailSender, times(1)).send(mimeMessage);
        assertThat(mimeMessage.getSubject()).isEqualTo("Asunto de prueba");
        String to = ((InternetAddress) mimeMessage.getRecipients(MimeMessage.RecipientType.TO)[0]).getAddress();
        assertThat(to).isEqualTo("destino@example.com");

        MimeMultipart mixed = (MimeMultipart) mimeMessage.getContent();
        assertThat(mixed.getCount()).isGreaterThanOrEqualTo(1);

        BodyPart firstPart = mixed.getBodyPart(0);
        Object content = firstPart.getContent();
        String htmlText;
        if (content instanceof MimeMultipart) {
            MimeMultipart inner = (MimeMultipart) content;
            BodyPart innerPart = inner.getBodyPart(0);
            htmlText = innerPart.getContent().toString();
        } else {
            htmlText = content.toString();
        }
        assertThat(htmlText).contains("Contenido HTML");
    }

    @Test
    void testEnviarEmailConAdjuntoEnvíaMensajeConAdjunto() throws Exception {
        byte[] datosAdjunto = {0x01, 0x02, 0x03};

        service.sendEmailWithAttachment(
                "otro@example.com",
                "Asunto con adjunto",
                "<b>Hola</b>",
                datosAdjunto,
                "documento.pdf"
        );

        verify(mailSender, times(1)).send(mimeMessage);

        MimeMultipart mixed = (MimeMultipart) mimeMessage.getContent();
        assertThat(mixed.getCount()).isGreaterThanOrEqualTo(2);

        BodyPart firstPart = mixed.getBodyPart(0);
        Object content = firstPart.getContent();
        String htmlText;
        if (content instanceof MimeMultipart) {
            MimeMultipart inner = (MimeMultipart) content;
            BodyPart innerPart = inner.getBodyPart(0);
            htmlText = innerPart.getContent().toString();
        } else {
            htmlText = content.toString();
        }
        assertThat(htmlText).contains("<b>Hola</b>");

        BodyPart attachmentPart = mixed.getBodyPart(1);
        DataHandler dh = attachmentPart.getDataHandler();
        assertThat(dh.getContentType()).startsWith("application/pdf");
    }
}
