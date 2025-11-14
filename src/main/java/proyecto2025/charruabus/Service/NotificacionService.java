package proyecto2025.charruabus.Service;

import jakarta.mail.MessagingException;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import proyecto2025.charruabus.Model.*;
import proyecto2025.charruabus.Repository.CompraRepository;
import proyecto2025.charruabus.Repository.TokenMobileAppRepository;
import proyecto2025.charruabus.Type.TipoCancelacionCompra;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class NotificacionService {
    private final EmailService emailService;
    private final PushNotificationService pushNotificationService;
    private final CompraRepository compraRepository;
    private final TokenMobileAppRepository tokenMobileAppRepository;

    @Async
    public void enviarTicketAsync(byte[] pdfBytes, Long compraId, Cliente cliente) {
        String subject  = "CharrúaBus – Confirmación de Compra #" + compraId;
        String body = String.format(
                """
                <html>
                  <body style="font-family: Arial, sans-serif; background-color: #f5f5f5; margin:0; padding:20px;">
                    <div style="max-width:600px; margin:0 auto; background:#ffffff; border-radius:8px; overflow:hidden; box-shadow:0 0 10px rgba(0,0,0,0.1);">
                      <div style="background-color:#3c81f6; color:#ffffff; padding:20px; text-align:center;">
                        <h1 style="margin:0; font-size:24px;">¡Tu pasaje está listo!</h1>
                      </div>
                      <div style="padding:30px; color:#555555;">
                        <p style="font-size:16px; line-height:1.5;">
                          Hola <b>%s %s</b>,
                        </p>
                        <p style="font-size:16px; line-height:1.5;">
                          Gracias por confiar en CharrúaBus. Tu pasaje en formato PDF viene adjunto a este correo.
                        </p>
                        <p style="font-size:16px; line-height:1.5;">
                          Por favor, descarga el archivo adjunto y preséntalo al abordar.
                        </p>
                        <p style="font-size:14px; color:#555555;">
                          Si tienes alguna consulta, escríbenos a 
                          <a href="mailto:charruabus@gmail.com">charruabus@gmail.com</a>.
                        </p>
                      </div>
                      <div style="background:#f5f5f5; color:#777777; padding:15px; text-align:center; font-size:12px;">
                        © 2025 CharruBus. Todos los derechos reservados.
                      </div>
                    </div>
                  </body>
                </html>
                """,
                cliente.getNombre(), cliente.getApellido()
        );
        String filename = "ticket-" + compraId + ".pdf";

        // Enviar e-mail
        try {
            emailService.sendEmailWithAttachment(
                    cliente.getEmail(),
                    subject,
                    body,
                    pdfBytes,
                    filename
            );
        } catch (MessagingException ex) {
            log.error("Error enviando e-mail confirmación compra {}: {}", compraId, ex.getMessage(), ex);
        }
    }

    @Async
    public void enviarNotificacionPushAsync(Long compraId, String titulo, String cuerpo) {
        Compra compra = compraRepository.findById(compraId)
                .orElseThrow(() -> new EntityNotFoundException("Compra no encontrada: " + compraId));

        List<TokenMobileApp> mobileTokens = tokenMobileAppRepository.findByClienteId(compra.getCliente().getId());

        // Recorro todos los tokensMobile asociados al cliente
        for (TokenMobileApp tokenMobile : mobileTokens) {
            String token = tokenMobile.getToken();
            if (token != null && !token.isBlank()) {
                try {
                    pushNotificationService.enviarNotificacion(token, titulo, cuerpo);
                    log.info("Push enviado a token {} para compra {}", token, compraId);
                } catch (Exception e) {
                    log.error("Error enviando push al token {} para compra {}", token, compraId, e);
                }
            }
        }
    }

    @Async
    public void sendVerificationEmailAsync(Usuario user, String token) {
        String subject = "CharruaBus - Verificacion de cuenta";

        String htmlMessage = """
                <html>
                  <body style="font-family: Arial, sans-serif; background-color: #f5f5f5; margin: 0; padding: 0;">
                   <div style="max-width: 600px; margin: 40px auto; background-color: #ffffff; border-radius: 8px; overflow: hidden; box-shadow: 0 0 10px rgba(0,0,0,0.1);">
                     <div style="background-color: #3c81f6; color: #ffffff; padding: 20px; text-align: center;">
                       <h1 style="margin: 0; font-size: 24px;">Verificación de Cuenta</h1>
                      </div>
                      <div style="padding: 30px;">
                        <p style="margin:0 0 16px; font-size:16px; line-height:1.5; color:#555555;">
                          Hola <b>
                            """
                                 + user.getNombre() + " " + user.getApellido() +
                             """                     
                          </b>
                        </p>
                        <p style="color: #555555; font-size: 16px; line-height: 1.5;">
                          Gracias por unirte a CharruaBus. Para completar tu registro, ingresa el siguiente código de verificación:
                        </p>
                        <div style="text-align: center; margin: 30px 0;">
                          <span style="
                             display: inline-block;
                             background-color: #f8f9fa;
                             color: #333333;
                             font-size: 24px;
                             font-weight: bold;
                             padding: 15px 30px;
                             border-radius: 5px;
                             letter-spacing: 2px;
                          ">"""
                            + token + """
                          </span>
                        </div>
                        <p style="color: #555555; font-size: 16px; line-height: 1.5;">
                          Si no solicitaste este código, puedes ignorar este correo y tu cuenta no se activará.
                        </p>
                        <hr style="border: none; border-top: 1px solid #eeeeee; margin: 30px 0;" />
                        <p style="color: #999999; font-size: 14px; line-height: 1.4;">
                          Este código expirará en 2 horas.
                        </p>
                      </div>
                      <div style="background-color: #f5f5f5; color: #777777; padding: 15px; text-align: center; font-size: 13px;">
                        © 2025 CharruaBus. Todos los derechos reservados.
                      </div>
                    </div>
                  </body>
                </html>
                """;

        try {
            this.emailService.sendEmail(user.getEmail(), subject, htmlMessage);
        } catch (MessagingException e) {
            log.error("Error enviando e-mail de verificación {}: {}", user.getEmail(), e.getMessage(), e);
        }
    }

    @Async
    public void sendCompraCanceladaEmail(Cliente user, Compra compra, TipoCancelacionCompra tipo) {
        String subject = "CharruaBus - Compra Cancelada";

        String htmlMessage;

        if (tipo == TipoCancelacionCompra.AUTOMATICA) {
            htmlMessage = generarHtmlAutomatico(user, compra);
        } else {
            htmlMessage = generarHtmlManual(user, compra);
        }

        try {
            this.emailService.sendEmail(user.getEmail(), subject, htmlMessage);
        } catch (MessagingException e) {
            log.error("Error enviando e-mail de cancelación de compra {}: {}", compra.getId(), e.getMessage(), e);
        }
    }

    @Async
    public void sendResetPasswordEmailAsync(Usuario user, String token) {
        String subject = "CharruaBus - Recuperación de contraseña";

        String htmlMessage = """
                <html>
                        <body style="font-family: Arial, sans-serif; background-color: #f5f5f5; margin: 0; padding: 0;">
                          <div style="max-width: 600px; margin: 40px auto; background-color: #ffffff; border-radius: 8px; overflow: hidden; box-shadow: 0 0 10px rgba(0,0,0,0.1);">
                            <div style="background-color: #3c81f6; color: #ffffff; padding: 20px; text-align: center;">
                              <h1 style="margin: 0; font-size: 24px;">Reseteo de Contraseña</h1>
                            </div>
                            <div style="padding: 30px;">
                           <p style="margin:0 0 16px; font-size:16px; line-height:1.5; color:#555555;">
                              Hola <b>
                                """
                                     + user.getNombre() + " " + user.getApellido() +
                                 """
                              </b>
                            </p>
                           <p style="color: #555555; font-size: 16px; line-height: 1.5;">
                             Hemos recibido una solicitud para restablecer la contraseña asociada a este correo. Si fuiste tú, ingresa el siguiente código en la app para continuar:
                           </p>
                           <div style="text-align: center; margin: 30px 0;">
                             <span style="
                                 display: inline-block;
                                 background-color: #f8f9fa;
                                 color: #333333;
                                 font-size: 24px;
                                 font-weight: bold;
                                 padding: 15px 30px;
                                 border-radius: 5px;
                                 letter-spacing: 2px;
                             ">""" + token + """
                                </span>
                              </div>
                              <p style="color: #555555; font-size: 16px; line-height: 1.5;">
                                Si no solicitaste este cambio de contraseña, simplemente ignora este mensaje y tu contraseña permanecerá sin cambios.
                              </p>
                              <hr style="border: none; border-top: 1px solid #eeeeee; margin: 30px 0;" />
                              <p style="color: #999999; font-size: 14px; line-height: 1.4;">
                                Este código expirará en 2 horas. Si necesitas otro código, vuelve a solicitarlo.
                              </p>
                            </div>
                            <div style="background-color: #f5f5f5; color: #777777; padding: 15px; text-align: center; font-size: 13px;">
                              © 2025 CharruaBus. Todos los derechos reservados.
                            </div>
                          </div>
                        </body>
                      </html>
        """;

        try {
            this.emailService.sendEmail(user.getEmail(), subject, htmlMessage);
        } catch (MessagingException e) {
            log.error("Error enviando e-mail de reseteo de password {}: {}", user.getEmail(), e.getMessage(), e);
        }
    }

    @Async
    public void sendReminderViajeAsync(Compra compra, List<Pasaje> pasajes) {
        Cliente cliente = compra.getCliente();
        String fechaSalida = pasajes.get(0)
                .getViajeAsiento()
                .getViaje()
                .getFechaHoraSalida()
                .format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));
        String origen = pasajes.get(0)
                .getParadaOrigen().getLocalidad().getNombreDepartamento();
        String destino = pasajes.get(0)
                .getParadaDestino().getLocalidad().getNombreDepartamento();
        String numeroBus = String.valueOf(pasajes.get(0)
                .getViajeAsiento().getAsiento().getOmnibus().getId());
        String asientos = pasajes.stream()
                .map(p -> String.valueOf(p.getViajeAsiento().getAsiento().getNumero()))
                .collect(Collectors.joining(", "));

        String subject = "CharrúaBus – Recordatorio: Tu viaje está por comenzar – Compra #" + compra.getId();

        String body = """
        <html>
          <body style="font-family: Arial, sans-serif; background:#f5f5f5; padding:20px;">
            <div style="max-width:600px; margin:0 auto; background-color: #ffffff; border-radius:8px; overflow:hidden; box-shadow:0 0 10px rgba(0,0,0,0.1);">
              <div style="background:#28a745; color:#ffffff; padding:20px; text-align:center;">
                <h1 style="margin:0; font-size:24px;">¡Tu viaje está por comenzar!</h1>
              </div>
              <div style="padding:30px; color:#555555;">
                <p style="margin:0 0 16px; font-size:16px; line-height:1.5;">
                  Hola <b>%s %s</b>,
                </p>
                <p style="margin:0 0 16px; font-size:16px; line-height:1.5;">
                  Tu viaje de <b>%s</b> a <b>%s</b> sale el <b>%s</b>.
                </p>
                <p style="margin:0 0 16px; font-size:16px; line-height:1.5;">
                  N° Ómnibus: <b>%s</b>.
                </p>
                <p style="margin:0 0 16px; font-size:16px; line-height:1.5;">
                  Tus asientos: <b>%s</b>.
                </p>
                <p style="margin:0 0 16px; font-size:16px; line-height:1.5;">
                  Por favor, llega con anticipación a la terminal de salida.
                </p>
                <p style="margin:0; font-size:16px; line-height:1.5;">
                  Si tienes dudas, contáctanos a <a href="mailto:charruabus@gmail.com">charruabus@gmail.com</a>.
                </p>
              </div>
              <div style="background:#f5f5f5; color:#777777; padding:15px; text-align:center; font-size:12px; border-top:1px solid #eeeeee;">
                © 2025 CharrúaBus. Todos los derechos reservados.
              </div>
            </div>
          </body>
        </html>
        """.formatted(
                cliente.getNombre(),
                cliente.getApellido(),
                origen,
                destino,
                fechaSalida,
                numeroBus,
                asientos
        );

        try {
            emailService.sendEmail(cliente.getEmail(), subject, body);
        } catch (MessagingException ex) {
            log.error("Error enviando recordatorio por e-mail para compra {}: {}", compra.getId(), ex.getMessage(), ex);
        }
    }

    @Async
    public void sendReasignacionCompraEmailAsync(Compra compra, List<Pasaje> pasajes) {
        Cliente cliente = compra.getCliente();
        Viaje viaje = pasajes.get(0).getViajeAsiento().getViaje();
        String fechaSalida = viaje.getFechaHoraSalida()
                .format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));
        String origen = pasajes.get(0)
                .getParadaOrigen().getLocalidad().getNombreDepartamento();
        String destino = pasajes.get(0)
                .getParadaDestino().getLocalidad().getNombreDepartamento();
        String numeroBus = String.valueOf(pasajes.get(0)
                .getViajeAsiento().getAsiento()
                .getOmnibus().getId());
        String asientos = pasajes.stream()
                .map(p -> String.valueOf(p.getViajeAsiento().getAsiento().getNumero()))
                .collect(Collectors.joining(", "));

        String subject = "CharrúaBus – Reasignación de asientos – Compra #" + compra.getId();

        String body = """
        <html>
          <body style="font-family: Arial, sans-serif; background-color: #f5f5f5; margin:0; padding:20px;">
            <div style="max-width:600px; margin:0 auto; background-color:#ffffff; border-radius:8px; overflow:hidden; box-shadow:0 0 10px rgba(0,0,0,0.1);">
              <div style="background:#17a2b8; color:#ffffff; padding:20px; text-align:center;">
                <h1 style="margin:0; font-size:24px;">Reasignación de Asientos</h1>
              </div>
              <div style="padding:30px; color:#555555;">
                              <p >

                <p style="margin:0 0 16px; font-size:16px; line-height:1.5; color:#555555;">
                    Hola <b>%s %s</b>,
                </p>
                <p style="margin:0 0 16px; font-size:16px; line-height:1.5; color:#555555;">
                    Te informamos que tus asientos para el viaje de <b>%s</b> a <b>%s</b> programado para el <b>%s</b> han sido reasignados.
                </p>
                <p style="margin:0 0 16px; font-size:16px; line-height:1.5; color:#555555;">
                    <b>N° Ómnibus:</b> %s
                </p>
                <p style="margin:0 0 16px; font-size:16px; line-height:1.5; color:#555555;">
                    <b>Tus asientos: </b> %s
                </p>
                <p style="margin:0; font-size:16px; line-height:1.5; color:#555555;">
                  Si tienes alguna consulta, por favor escríbenos a 
                  <a href="mailto:charruabus@gmail.com">charruabus@gmail.com</a>.
                </p>
              </div>
              <div style="background:#f5f5f5; color:#777777; padding:15px; text-align:center; font-size:12px; border-top:1px solid #eeeeee;">
                © 2025 CharrúaBus. Todos los derechos reservados.
              </div>
            </div>
          </body>
        </html>
        """.formatted(
                cliente.getNombre(),
                cliente.getApellido(),
                origen,
                destino,
                fechaSalida,
                numeroBus,
                asientos
        );

        try {
            emailService.sendEmail(
                    cliente.getEmail(),
                    subject,
                    body
            );
        } catch (MessagingException ex) {
            log.error("Error enviando email de reasignación para compra {}: {}",
                    compra.getId(), ex.getMessage(), ex);
        }
    }

    @Async
    public void sendCompraReembolsadaEmail(Cliente cliente, Compra compra, BigDecimal montoReembolsado) {
        String subject = "CharrúaBus – Tu compra #" + compra.getId() + " ha sido reembolsada";

        String body = """
        <html>
          <body style="font-family: Arial, sans-serif; background-color: #f5f5f5; margin:0; padding:20px;">
            <div style="max-width:600px; margin:0 auto; background-color: #ffffff; border-radius:8px; overflow:hidden; box-shadow:0 0 10px rgba(0,0,0,0.1);">
              <div style="background-color: #dc3545; color: #ffffff; padding:20px; text-align:center;">
                <h1 style="margin:0; font-size:24px;">Compra Reembolsada</h1>
              </div>
              <div style="padding:30px; color:#555555;">
                <p style="margin:0 0 16px; font-size:16px; line-height:1.5; color:#555555;">
                  Hola <b>%s %s</b>,
                </p>
                <p style="margin:0 0 16px; font-size:16px; line-height:1.5; color:#555555;">
                  Te informamos que hemos procesado un reembolso por un monto de 
                  $<strong>%s</strong> correspondiente a tu compra <strong>#%s</strong>.
                </p>
                <p style="margin:0 0 16px; font-size:16px; line-height:1.5; color:#555555;">
                  El cargo original se revertirá en el mismo medio de pago en los próximos días.
                </p>
                <p style="margin:0; font-size:16px; line-height:1.5; color:#555555;">
                  Si tienes alguna consulta, por favor escríbenos a 
                  <a href="mailto:charruabus@gmail.com">charruabus@gmail.com</a>.
                </p>
              </div>
              <div style="background-color: #f5f5f5; color:#777777; padding:15px; text-align:center; font-size:12px;">
                © 2025 CharrúaBus. Todos los derechos reservados.
              </div>
            </div>
          </body>
        </html>
        """.formatted(
                cliente.getNombre(),
                cliente.getApellido(),
                montoReembolsado.setScale(2, RoundingMode.HALF_UP).toPlainString(),
                compra.getId()
        );

        try {
            emailService.sendEmail(cliente.getEmail(), subject, body);
        } catch (MessagingException e) {
            log.error("Error enviando email de reembolso para compra {}: {}",
                    compra.getId(), e.getMessage(), e);
        }
    }

    @Async
    public void sendPasajeReembolsadoEmail(Cliente cliente,
                                           Pasaje pasaje,
                                           BigDecimal montoReintegrado) {
        String subject = "CharrúaBus – Reembolso de tu pasaje #" + pasaje.getId();
        Long compraId = pasaje.getCompra().getId();

        String body = """
        <html>
          <body style="font-family: Arial, sans-serif; background-color: #f5f5f5; margin:0; padding:20px;">
            <div style="max-width:600px; margin:0 auto; background-color: #ffffff;
                        border-radius:8px; overflow:hidden; box-shadow:0 0 10px rgba(0,0,0,0.1);">
              <div style="background-color: #dc3545; color: #ffffff; padding:20px; text-align:center;">
                <h1 style="margin:0; font-size:24px;">Reembolso de pasaje</h1>
              </div>
              <div style="padding:30px; color:#555555;">
                <p style="margin:0 0 16px; font-size:16px; line-height:1.5;">
                  Hola <b>%s %s</b>,
                </p>
                <p style="margin:0 0 16px; font-size:16px; line-height:1.5;">
                  Te confirmamos que hemos procesado un reembolso de $<strong>%s</strong>
                  para tu pasaje <strong>#%s</strong> de la compra <strong>#%s</strong>.
                </p>
                <p style="margin:0 0 16px; font-size:16px; line-height:1.5;">
                  El importe será devuelto a tu método de pago en los próximos días.
                </p>
                <p style="margin:0; font-size:16px; line-height:1.5;">
                  Para más información, contáctanos en
                  <a href="mailto:charruabus@gmail.com">charruabus@gmail.com</a>.
                </p>
              </div>
              <div style="background-color: #f5f5f5; color:#777777; padding:15px;
                          text-align:center; font-size:12px;">
                © 2025 CharrúaBus. Todos los derechos reservados.
              </div>
            </div>
          </body>
        </html>
        """.formatted(
                cliente.getNombre(),
                cliente.getApellido(),
                montoReintegrado.setScale(2, RoundingMode.HALF_UP).toPlainString(),
                pasaje.getId(),
                compraId
        );

        try {
            emailService.sendEmail(cliente.getEmail(), subject, body);
        } catch (MessagingException e) {
            log.error("Error enviando email de reembolso para pasaje {}: {}", pasaje.getId(), e.getMessage(), e);
        }
    }

    private String generarHtmlAutomatico(Usuario user, Compra compra) {
        return """
                  <html>
                    <body style="font-family: Arial, sans-serif; background-color: #f5f5f5; margin: 0; padding: 0;">
                      <div style="max-width: 600px; margin: 40px auto; background-color: #ffffff; border-radius: 8px; overflow: hidden; box-shadow: 0 0 10px rgba(0,0,0,0.1);">
                        <div style="background-color: #dc3545; color: #ffffff; padding: 20px; text-align: center;">
                              <h1 style="margin: 0; font-size: 24px;">Compra Cancelada</h1>
                        </div>
                        <div style="padding: 30px; color: #555555;">
                          <p style="margin:0 0 16px; font-size:16px; line-height:1.5; color:#555555;">
                            Hola <b>
                              """
                                   + user.getNombre() + " " + user.getApellido() +
                               """
                            </b>
                          </p>
                          <p style="font-size: 16px; line-height: 1.5;">
                              Te informamos que tu compra <strong>#
                              """
                                + compra.getId() +
                              """
                              </strong> ha sido cancelada automáticamente.
                          </p>
                          <p style="font-size: 16px; line-height: 1.5;">
                            El periodo de venta para el viaje seleccionado ha finalizado, por lo que los asientos han sido liberados y la sesión de pago cancelada.
                          </p>
                          <p style="font-size: 16px; line-height: 1.5;">
                            No se ha generado ningún cargo. Puedes consultar otras opciones de viaje en nuestra plataforma.
                          </p>
                          <p style="font-size: 16px; line-height: 1.5;">
                            Para asistencia, contacta a nuestro equipo de soporte en <a href="mailto:charruabus@gmail.com">charruabus@gmail.com</a>
                          </p>
                        </div>
                        <div style="background-color: #f5f5f5; color: #777777; padding: 15px; text-align: center; font-size: 12px;">
                          © 2025 CharruaBus. Todos los derechos reservados.
                        </div>
                      </div>
                    </body>
                  </html>
                """;
    }

    private String generarHtmlManual(Usuario user, Compra compra) {
        return """
                <html>
                    <body style="font-family: Arial, sans-serif; background-color: #f5f5f5; margin: 0; padding: 0;">
                      <div style="max-width: 600px; margin: 40px auto; background-color: #ffffff; border-radius: 8px; overflow: hidden; box-shadow: 0 0 10px rgba(0,0,0,0.1);">
                        <div style="background-color: #dc3545; color: #ffffff; padding: 20px; text-align: center;">
                              <h1 style="margin: 0; font-size: 24px;">Compra Cancelada</h1>
                      </div>
                      <div style="padding: 30px; color: #555555;">
                          <p style="margin:0 0 16px; font-size:16px; line-height:1.5; color:#555555;">
                            Hola <b>
                              """
                                   + user.getNombre() + " " + user.getApellido() + """
                          </b>
                          </p>
                        <p style="font-size: 16px; line-height: 1.5;">
                          Se ha cancelado tu compra <strong>
                            #"""
                            + compra.getId() +
                            """
                        </strong>.
                        </p>
                        <p style="font-size: 16px; line-height: 1.5;">
                          La sesión de pago ha sido cancelada y los asientos asociados han sido liberados.
                        </p>
                        <p style="font-size: 16px; line-height: 1.5;">
                          Si deseas realizar una nueva reserva, visita nuestra web y selecciona otro viaje disponible.
                        </p>
                        <p style="font-size: 16px; line-height: 1.5;">
                          Para cualquier consulta, escríbenos a <a href="mailto:charruabus@gmail.com">charruabus@gmail.com</a>
                        </p>
                      </div>
                      <div style="background-color: #f5f5f5; color: #777777; padding: 15px; text-align: center; font-size: 12px;">
                        © 2025 CharruaBus. Todos los derechos reservados.
                      </div>
                    </div>
                  </body>
                </html>
                """;
    }
}
