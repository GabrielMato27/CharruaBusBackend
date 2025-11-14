package proyecto2025.charruabus.Service;

import com.stripe.exception.StripeException;
import com.stripe.model.Refund;
import com.stripe.model.checkout.Session;
import com.stripe.param.RefundCreateParams;
import com.stripe.param.checkout.SessionCreateParams;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import proyecto2025.charruabus.Dto.Compra.*;
import proyecto2025.charruabus.Dto.Estadisticas.EstadisticaClienteComprasDto;
import proyecto2025.charruabus.Dto.Pasaje.PasajeDto;
import proyecto2025.charruabus.Exception.BusinessException;
import proyecto2025.charruabus.Exception.InternalServerErrorException;
import proyecto2025.charruabus.Exception.PaymentFailedException;
import proyecto2025.charruabus.Model.*;
import proyecto2025.charruabus.Publisher.NotificacionPublisher;
import proyecto2025.charruabus.Repository.*;
import proyecto2025.charruabus.Type.*;
import proyecto2025.charruabus.Util.ConfigUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
@RequiredArgsConstructor
public class CompraService {
    private final CompraRepository compraRepository;
    private final PasajeRepository pasajeRepository;
    private final ViajeRepository viajeRepository;
    private final UsuarioRepository usuarioRepository;
    private final ViajeAsientoRepository viajeAsientoRepository;
    private final ConfiguracionSistemaService configuracionSistemaService;
    private final NotificacionService notificacionService;
    private final PdfService pdfService;
    private final PasajeService pasajeService;
    private final NotificacionUsuarioService notificacionUsuarioService;
    public final NotificacionPublisher notificacionPublisher;

    private static final String CONFIGURACION_DESCUENTO_ESTUDIANTE = "descuento_estudiante";
    private static final String CONFIGURACION_DESCUENTO_JUBILADO   = "descuento_jubilado";
    private static final String CONFIGURACION_LIMITE_PASAJES   = "limite_pasajes";

    @Transactional
    public CompraResponseDto iniciarCompra(
        CompraRequestDto requestDto,String actorUsername,TipoDispositivo tipoDispositivo
    ) throws Exception {
        // Cargar cliente/vendedor
        Usuario actor = usuarioRepository
                .findByEmailAndActivoTrue(actorUsername)
                .orElseThrow(() -> new EntityNotFoundException("Usuario no encontrado: " + actorUsername));

        Cliente cliente;
        Vendedor vendedor = null;

        if (actor.getRol() == TipoRol.CLIENTE && !actor.getId().equals(requestDto.getClienteId())) {
            throw new BusinessException("No puede comprar a nombre de otro cliente");
        }

        if (actor.getRol() == TipoRol.CLIENTE) {
            cliente = (Cliente) actor;
        } else {
            vendedor = (Vendedor) actor;
            cliente = usuarioRepository.findById(requestDto.getClienteId())
                    .filter(u -> u instanceof Cliente && u.isEnabled())
                    .map(u -> (Cliente) u)
                    .orElseThrow(() -> new EntityNotFoundException("Cliente no encontrado: " + requestDto.getClienteId()));
        }

        // Validar existencia y fechas de los viajes
        Viaje viajeIda = viajeRepository.findById(requestDto.getViajeIdaId())
                .orElseThrow(() -> new BusinessException("No existe el viaje de ida con id " + requestDto.getViajeIdaId()));
        if (viajeIda.getFechaHoraSalida().isBefore(LocalDateTime.now())) {
            throw new BusinessException("El viaje de ida con id "
                    + requestDto.getViajeIdaId() + " ya partió o su salida es anterior a la fecha actual");
        }

        if (!viajeIda.isVentaDisponible()) {
            throw new BusinessException("El viaje de ida con id "
                    + requestDto.getViajeIdaId() + " ya no está disponible para venta");
        }

        Viaje viajeVuelta = null;
        if (requestDto.getViajeVueltaId() != null) {
            viajeVuelta = viajeRepository.findById(requestDto.getViajeVueltaId())
                    .orElseThrow(() -> new BusinessException("No existe el viaje de vuelta con id " + requestDto.getViajeVueltaId()));

            if (viajeVuelta.getFechaHoraSalida().isBefore(LocalDateTime.now())) {
                throw new BusinessException("El viaje de vuelta con id "
                        + requestDto.getViajeVueltaId() + " ya partió o su salida es anterior a la fecha actual");
            }

            if (!viajeVuelta.isVentaDisponible()) {
                throw new BusinessException("El viaje de vuelta con id "
                        + requestDto.getViajeVueltaId() + " ya no está disponible para venta");
            }

            if (viajeVuelta.getFechaHoraSalida().isBefore(viajeIda.getFechaHoraLlegada())) {
                throw new BusinessException("La salida de la vuelta ("
                        + viajeVuelta.getFechaHoraSalida()
                        + ") debe ser posterior a la llegada de la ida ("
                        + viajeIda.getFechaHoraLlegada() + ")");
            }
        }

        List<ViajeAsiento> idaAsientos = viajeAsientoRepository
                .findAndLockDisponibles(requestDto.getViajeIdaId(), requestDto.getAsientosIda());

        List<ViajeAsiento> vueltaAsientos = requestDto.getViajeVueltaId() != null
                ? viajeAsientoRepository.findAndLockDisponibles(requestDto.getViajeVueltaId(), requestDto.getAsientosVuelta())
                : List.of();

        // Validar que las paradas existan en cada viaje
        Parada paradaIdaOrigen  = validateParadaEnViaje(viajeIda, requestDto.getLocalidadOrigenId());
        Parada paradaIdaDestino = validateParadaEnViaje(viajeIda, requestDto.getLocalidadDestinoId());

        if (paradaIdaDestino.getOrden() <= paradaIdaOrigen.getOrden()) {
            throw new BusinessException(
                    "En el viaje de ida, la parada de destino (orden=" + paradaIdaDestino.getOrden() +
                            ") debe ocurrir después de la de origen (orden=" + paradaIdaOrigen.getOrden() + ")."
            );
        }

        Parada paradaVueltaOrigen  = null;
        Parada paradaVueltaDestino = null;
        if (viajeVuelta != null) {
            paradaVueltaOrigen  = validateParadaEnViaje(viajeVuelta, requestDto.getParadaOrigenVueltaId());
            paradaVueltaDestino = validateParadaEnViaje(viajeVuelta, requestDto.getParadaDestinoVueltaId());

            if (paradaVueltaDestino.getOrden() <= paradaVueltaOrigen.getOrden()) {
                throw new BusinessException(
                        "En el viaje de vuelta, la parada de origen (orden=" + paradaVueltaOrigen.getOrden() +
                                ") debe ocurrir después de la de destino (orden=" + paradaVueltaDestino.getOrden() + ")."
                );
            }
        }

        // Validar disponibilidad
        int solicitadosIda = requestDto.getAsientosIda().size();
        int solicitadosVuelta = requestDto.getAsientosVuelta() != null
                ? requestDto.getAsientosVuelta().size()
                : 0;

        int limitePasajes = configuracionSistemaService.getValorConfiguracionInt(CONFIGURACION_LIMITE_PASAJES, 5);

        if (solicitadosIda > limitePasajes || solicitadosVuelta > limitePasajes) {
            throw new BusinessException(String.format("Sólo se pueden reservar %d asientos por viaje", limitePasajes));
        }

        int reservadosIda  = idaAsientos.size();
        int reservadosVuelta = vueltaAsientos.size();

        int totalSolicitado = solicitadosIda + solicitadosVuelta;
        int totalReservado  = reservadosIda  + reservadosVuelta;

        if (totalReservado != totalSolicitado) {
            throw new BusinessException(
                    String.format("Sólo se pudieron reservar %d de %d asientos solicitados",
                            totalReservado, totalSolicitado)
            );
        }

        List<ViajeAsiento> todosAsientos = new ArrayList<>();
        todosAsientos.addAll(idaAsientos);
        todosAsientos.addAll(vueltaAsientos);
        todosAsientos.forEach(va -> va.setEstado(TipoEstadoAsiento.RESERVADO));
        viajeAsientoRepository.saveAll(todosAsientos);

        // Construir Pasaje por asiento (precio base), sin descuento aún
        List<Pasaje> pasajesIda = idaAsientos.stream()
                .map(va -> buildPasaje(
                        va,
                        requestDto.getLocalidadOrigenId(),
                        requestDto.getLocalidadDestinoId()
                ))
                .toList();

        List<Pasaje> pasajesVuelta = Optional.ofNullable(requestDto.getViajeVueltaId())
                .map(idV -> vueltaAsientos.stream()
                        .map(va -> buildPasaje(
                                va,
                                requestDto.getParadaOrigenVueltaId(),
                                requestDto.getParadaDestinoVueltaId()
                        ))
                        .toList()
                )
                .orElse(List.of());

        List<Pasaje> pasajes = Stream.concat(pasajesIda.stream(), pasajesVuelta.stream())
                .toList();

        // Aplicar descuento individual y calcular subtotal de cada pasaje
        aplicarDescuentosPorPasaje(cliente, pasajes);

        // Crear línea de items para Stripe Checkout
        List<SessionCreateParams.LineItem> lineItems = pasajes.stream()
                .map(p -> SessionCreateParams.LineItem.builder()
                        .setQuantity(1L)
                        .setPriceData(SessionCreateParams.LineItem.PriceData.builder()
                                .setCurrency("uyu")
                                .setUnitAmount(p.getSubtotal().multiply(BigDecimal.valueOf(100)).longValue())
                                .setProductData(SessionCreateParams.LineItem.PriceData.ProductData.builder()
                                        .setName("Viaje " + p.getViajeAsiento().getViaje().getId() +
                                                " - Asiento " + p.getViajeAsiento().getAsiento().getNumero())
                                        .build())
                                .build())
                        .build())
                .toList();

        // Crear Checkout Session con expiración a 30 minutos
        long expiresAt = Instant.now().getEpochSecond() + 30 * 60;
        String cancelUrl, successUrl;

        if (tipoDispositivo == TipoDispositivo.MOBILE) {
            String domain = ConfigUtils.get("BASE_URL");
            successUrl = domain + "/redirect-pago/exitoso?session_id={CHECKOUT_SESSION_ID}";
            cancelUrl = domain + "/redirect-pago/cancelado?session_id={CHECKOUT_SESSION_ID}";
        } else {
            String domain = ConfigUtils.get("URL_FRONT");
            successUrl = domain + "/comprar/redirect/exito?session_id={CHECKOUT_SESSION_ID}";
            cancelUrl = domain + "/comprar/redirect/cancelada?session_id={CHECKOUT_SESSION_ID}";
        }

        SessionCreateParams sessionParams = SessionCreateParams.builder()
                .setMode(SessionCreateParams.Mode.PAYMENT)
                .setSuccessUrl(successUrl)
                .setCancelUrl(cancelUrl)
                .setExpiresAt(expiresAt)
                .addAllLineItem(lineItems)
                .build();
        Session session;
        try {
            session = Session.create(sessionParams);
        } catch (com.stripe.exception.StripeException e) {
            throw new BusinessException("Error al crear sesión de pago: " + e.getMessage());
        }
        // Persistir Compra y sus Pasajes (estado PENDING / RESERVADO)
        BigDecimal totalFinal = pasajes.stream()
                .map(Pasaje::getSubtotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        Compra compra = Compra.builder()
                .orderId(session.getId())
                .paymentIntentId(session.getPaymentIntent())
                .precioActual(totalFinal)
                .precioOriginal(totalFinal)
                .fechaCompra(LocalDateTime.now())
                .cliente(cliente)
                .vendedor(vendedor)
                .estado(TipoEstadoCompra.PENDIENTE)
                .pasajes(pasajes)
                .build();
        pasajes.forEach(p -> p.setCompra(compra));
        compraRepository.save(compra);

        return CompraResponseDto.builder()
                .sessionUrl(session.getUrl())
                .sessionId(session.getId())
                .compraId(compra.getId())
                .build();
    }

    @Transactional
    public CompraResponseDto confirmarCompra(String sessionId) {
        Compra compra = compraRepository.findByOrderId(sessionId)
                .orElseThrow(() -> new EntityNotFoundException("Compra no encontrada: " + sessionId));

        CompraResponseDto responseDto = CompraResponseDto.builder()
                .compraId(compra.getId())
                .build();

        if (compra.getEstado().equals(TipoEstadoCompra.COMPLETADA)) return responseDto;

        if (compra.getEstado() != TipoEstadoCompra.PENDIENTE) {
            throw new BusinessException("Solo se puede confirmar una compra pendiente.");
        }

        try {
            // Obtiene la sesión desde Stripe
            Session session = Session.retrieve(sessionId);

            // Verifica si el pago fue exitoso
            if ("paid".equals(session.getPaymentStatus())) {
                compra.setEstado(TipoEstadoCompra.COMPLETADA);
                compra.setPaymentIntentId(session.getPaymentIntent());
                compraRepository.saveAndFlush(compra);

                // Marcar todos los asientos CONFIRMADO
                List<Pasaje> pasajes = pasajeRepository.findByCompraId(compra.getId());
                List<ViajeAsiento> va = pasajes.stream()
                        .map(Pasaje::getViajeAsiento)
                        .peek(a -> a.setEstado(TipoEstadoAsiento.CONFIRMADO))
                        .collect(Collectors.toList());
                viajeAsientoRepository.saveAllAndFlush(va);

                // Confirmar Pasajes
                pasajes.forEach(pasaje -> pasaje.setEstadoPasaje(TipoEstadoPasaje.CONFIRMADO));
                pasajeRepository.saveAllAndFlush(pasajes);

                // Notificacion Email
                byte[] pdfArray = this.generarPdfCompra(compra.getId());
                notificacionService.enviarTicketAsync(pdfArray, compra.getId(), compra.getCliente());
                // Notificacion Push
                String titulo = "✅ Compra confirmada";
                String mensaje = "Tu compra #" + compra.getId() + " ha sido procesada con éxito.";
                notificacionUsuarioService.guardar(compra.getCliente(), compra.getId(), titulo, mensaje, TipoNotificacion.COMPRA);
                notificacionService.enviarNotificacionPushAsync(compra.getId(), titulo, mensaje);
                notificacionPublisher.publish(compra.getCliente().getId(), titulo, mensaje);
            } else if ("expired".equals(session.getStatus())) {
                if (compra.getEstado() == TipoEstadoCompra.PENDIENTE) {
                    cancelarAsientosYMarcaCompra(compra);
                }
                throw new PaymentFailedException("El pago fue cancelado. Por favor, inténtalo de nuevo.");
            } else {
                throw new PaymentFailedException("Pago aún no confirmado. Por favor, inténtalo de nuevo.");
            }
        } catch (PaymentFailedException e) {
            throw e;
        } catch (Exception e) {
            throw new InternalServerErrorException("Hubo un error al intentar confirmar la compra: " + e.getMessage());
        }

        return responseDto;
    }

    @Transactional
    public void actualizarEstadoYAsientosPorSession(
            String sessionId,TipoEstadoCompra nuevoEstado,String paymentIntentId
    ) {
        Compra compra = compraRepository.findByOrderId(sessionId)
                .orElseThrow(() -> new EntityNotFoundException("Compra no encontrada: " + sessionId));

        if (compra.getEstado() == nuevoEstado) return;
        if (compra.getEstado() != TipoEstadoCompra.PENDIENTE) return;

        compra.setEstado(nuevoEstado);
        compra.setPaymentIntentId(paymentIntentId);
        compraRepository.saveAndFlush(compra);

        // Marcar todos los asientos CONFIRMADO
        List<Pasaje> pasajes = pasajeRepository.findByCompraId(compra.getId());
        List<ViajeAsiento> va = pasajes.stream()
                .map(Pasaje::getViajeAsiento)
                .peek(a -> a.setEstado(TipoEstadoAsiento.CONFIRMADO))
                .collect(Collectors.toList());
        viajeAsientoRepository.saveAllAndFlush(va);

        // Confirmar Pasajes
        pasajes.forEach(pasaje -> pasaje.setEstadoPasaje(TipoEstadoPasaje.CONFIRMADO));
        pasajeRepository.saveAllAndFlush(pasajes);

        // Notificacion Email
        byte[] pdfArray = this.generarPdfCompra(compra.getId());
        notificacionService.enviarTicketAsync(pdfArray, compra.getId(), compra.getCliente());
        // Notificacion Push
        String titulo = "✅ Compra confirmada";
        String mensaje = "Tu compra #" + compra.getId() + " ha sido procesada con éxito.";
        notificacionService.enviarNotificacionPushAsync(compra.getId(), titulo, mensaje);
        notificacionUsuarioService.guardar(compra.getCliente(), compra.getId(), titulo, mensaje, TipoNotificacion.COMPRA);
        notificacionPublisher.publish(compra.getCliente().getId(), titulo, mensaje);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public CompraResponseDto cancelarCompra(String sessionId, TipoCancelacionCompra tipo) {
        Compra compra = compraRepository.findByOrderId(sessionId)
                .orElseThrow(() -> new EntityNotFoundException("Compra no encontrada: " + sessionId));

        CompraResponseDto responseDto = CompraResponseDto.builder()
                .compraId(compra.getId())
                .build();

        if (compra.getEstado() == TipoEstadoCompra.CANCELADA) return responseDto;

        if (compra.getEstado() != TipoEstadoCompra.PENDIENTE) {
            throw new BusinessException("Solo se puede cancelar una compra pendiente.");
        }

        try {
            Session session = Session.retrieve(sessionId);
            String paymentStatus = session.getPaymentStatus();
            String checkoutStatus = session.getStatus();

            if ("paid".equals(paymentStatus)) {
                // Ya se pagó; no se puede cancelar, debe reembolsarse
                throw new PaymentFailedException("El pago ya se completó. Para revertir, inicie un reembolso.");
            }

            if ("expired".equals(checkoutStatus)) {
                // La sesión expiró sin pago: cancelamos en BD
                cancelarAsientosYMarcaCompra(compra);
                return responseDto;
            }

            // Luego liberamos asientos y marcamos compra como CANCELADA
            cancelarAsientosYMarcaCompra(compra);

            // Notificacion Email
            notificacionService.sendCompraCanceladaEmail(compra.getCliente(), compra, tipo);

            // Notificacion Push
            String titulo = "❌ Compra cancelada";
            String mensaje = "Tu compra #" + compra.getId() + " y sus pasajes asociados han sido cancelados.";
            notificacionService.enviarNotificacionPushAsync(compra.getId(), titulo, mensaje);
            notificacionUsuarioService.guardar(compra.getCliente(), compra.getId(), titulo, mensaje, TipoNotificacion.CANCELACION);
            notificacionPublisher.publish(compra.getCliente().getId(), titulo, mensaje);

            // Caso: sesión aún está "open" (ni pagada ni expirada)
            // la expiramos para que el usuario no pueda volver a pagar
            session.expire();
        } catch (StripeException e) {
            throw new InternalServerErrorException("Error al comunicarse con Stripe: " + e.getMessage());
        }

        return responseDto;
    }

    @Transactional
    public void cancelarCompraPorSession(String sessionId) {
        Compra compra = compraRepository.findByOrderId(sessionId)
                .orElseThrow(() -> new EntityNotFoundException("Compra no encontrada: " + sessionId));
        if (compra.getEstado() == TipoEstadoCompra.CANCELADA || compra.getEstado() == TipoEstadoCompra.REEMBOLSADA) return;
        if (compra.getEstado() == TipoEstadoCompra.PENDIENTE) {
            cancelarAsientosYMarcaCompra(compra);

            // Notificacion Email
            notificacionService.sendCompraCanceladaEmail(compra.getCliente(), compra, TipoCancelacionCompra.MANUAL);
            String titulo = "❌ Compra cancelada";
            String mensaje = "Tu compra #" + compra.getId() + " ha sido cancelada.";
            // Notificacion Push
            notificacionService.enviarNotificacionPushAsync(compra.getId(), titulo, mensaje);
            notificacionUsuarioService.guardar(compra.getCliente(), compra.getId(), titulo, mensaje, TipoNotificacion.CANCELACION);
            notificacionPublisher.publish(compra.getCliente().getId(), titulo, mensaje);
        }
    }

    public Page<CompraDto> obtenerHistorialCompras(
            Long clienteId,String actorUsername,FiltroBusquedaCompraDto filtro,Pageable pageable
    ) throws AccessDeniedException {
        Usuario actor = usuarioRepository
                .findByEmail(actorUsername)
                .orElseThrow(() -> new EntityNotFoundException("Usuario no encontrado: " + actorUsername));

        if (actor.getRol() == TipoRol.CLIENTE && !actor.getId().equals(clienteId)) {
            throw new AccessDeniedException("No autorizado");
        }

        Page<Compra> pagina;

        pagina = compraRepository.buscarPorClienteConFiltros(
                clienteId,
                filtro.getEstados(),
                filtro.getFechaDesde(),
                filtro.getFechaHasta(),
                filtro.getMontoMin(),
                filtro.getMontoMax(),
                pageable);

        return pagina.map(DtoService::compraToDto);
    }

    public Page<CompraDto> obtenerCompras(
            FiltroBusquedaCompraDto filtro,Pageable pageable
    ) {
        Page<Compra> pagina;

        pagina = compraRepository.buscaConFiltros(
                filtro.getEstados(),
                filtro.getFechaDesde(),
                filtro.getFechaHasta(),
                filtro.getMontoMin(),
                filtro.getMontoMax(),
                pageable);

        return pagina.map(DtoService::compraToDto);
    }

    @Transactional(readOnly = true)
    public void enviarRecordatorioViaje(Compra compra, Long viajeId) {
        // Busca el todos los pasajes CONFIRMADOS
        List<Pasaje> confirmados = compra.getPasajes().stream()
                .filter(p ->
                        p.getEstadoPasaje() == TipoEstadoPasaje.CONFIRMADO &&
                                p.getViajeAsiento().getViaje().getId().equals(viajeId)
                )
                .toList();

        if (confirmados.isEmpty()) {
            return;
        }

        // Notificacion por email
        notificacionService.sendReminderViajeAsync(compra, confirmados);
        // Notificacion Push
        Viaje viaje = confirmados.get(0).getViajeAsiento().getViaje();
        String fecha = viaje.getFechaHoraSalida()
                .format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));
        String origen = confirmados.get(0).getParadaOrigen()
                .getLocalidad().getNombreDepartamento();
        String destino = confirmados.get(0).getParadaDestino()
                .getLocalidad().getNombreDepartamento();

        String titulo   = "⏰ Recordatorio: Tu viaje comienza pronto";
        String mensaje   = "Tu viaje de "
                + origen + " a " + destino
                + " sale el " + fecha
                + ". ¡Te esperamos!";

        notificacionService.enviarNotificacionPushAsync(compra.getId(), titulo, mensaje);
        notificacionUsuarioService.guardar(compra.getCliente(), compra.getId(), titulo, mensaje, TipoNotificacion.CIERRE_VENTA);
        notificacionPublisher.publish(compra.getCliente().getId(), titulo, mensaje);
    }

    @Transactional(readOnly = true)
    public void notificarReasignacionOmnibus(Compra compra, Long viajeId) {
        // Filtrar sólo los pasajes confirmados o pendientes para ese viaje
        List<Pasaje> reasignados = compra.getPasajes().stream()
                .filter(p ->
                        (p.getEstadoPasaje() == TipoEstadoPasaje.CONFIRMADO ||
                                p.getEstadoPasaje() == TipoEstadoPasaje.PENDIENTE) &&
                                p.getViajeAsiento() != null &&
                                p.getViajeAsiento().getViaje().getId().equals(viajeId)
                )
                .toList();

        if (reasignados.isEmpty()) {
            return;
        }

        // Notificación Email
        notificacionService.sendReasignacionCompraEmailAsync(compra, reasignados);

        // Notificación push
        Viaje viaje = reasignados.get(0).getViajeAsiento().getViaje();
        String fecha = viaje.getFechaHoraSalida()
                .format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));
        String origen = reasignados.get(0).getParadaOrigen()
                .getLocalidad().getNombreDepartamento();
        String destino = reasignados.get(0).getParadaDestino()
                .getLocalidad().getNombreDepartamento();

        String titulo = "⚙️ Reasignación de asientos completada";
        String mensaje = String.format(
                "Tus asientos para el viaje de %s a %s programado para el %s " +
                "han sido reasignados correctamente.\n\n" +
                "¡Gracias por viajar con nosotros!",
                origen, destino, fecha
        );

        notificacionService.enviarNotificacionPushAsync(compra.getId(), titulo, mensaje);
        notificacionUsuarioService.guardar(compra.getCliente(), compra.getId(), titulo, mensaje, TipoNotificacion.REASIGNACION);
        notificacionPublisher.publish(compra.getCliente().getId(), titulo, mensaje);
    }

    public DetalleCompraDto obtenerDetalleCompra(Long compraId, String actorUsername) throws AccessDeniedException {
        Compra compra = compraRepository.findById(compraId)
                .orElseThrow(() -> new RuntimeException("Compra no encontrada con id " + compraId));

        Usuario actor = usuarioRepository
                .findByEmail(actorUsername)
                .orElseThrow(() -> new EntityNotFoundException("Usuario no encontrado: " + actorUsername));

        if (actor.getRol() == TipoRol.CLIENTE && !actor.getId().equals(compra.getCliente().getId())) {
            throw new AccessDeniedException("No autorizado");
        }

        List<PasajeDto> pasajesDto = compra.getPasajes()
                .stream()
                .map(DtoService::pasajeToDto)
                .collect(Collectors.toList());

        return DetalleCompraDto.builder()
                .id(compra.getId())
                .fechaCompra(compra.getFechaCompra())
                .precioActual(compra.getPrecioActual())
                .precioOriginal(compra.getPrecioOriginal())
                .vendedorId(compra.getVendedor() != null ? compra.getVendedor().getId() : null)
                .clienteId(compra.getCliente().getId())
                .cantidadPasajes(pasajesDto.size())
                .estado(compra.getEstado())
                .pasajes(pasajesDto)
                .build();
    }

    public byte[] generarPdfCompra(Long compraId, String actorUsername) throws AccessDeniedException {
        Compra compra = compraRepository.findById(compraId)
                .orElseThrow(() -> new EntityNotFoundException("Compra no encontrada: " + compraId));

        Usuario actor = usuarioRepository
                .findByEmail(actorUsername)
                .orElseThrow(() -> new EntityNotFoundException("Usuario no encontrado: " + actorUsername));

        if (actor.getRol() == TipoRol.CLIENTE && !actor.getId().equals(compra.getCliente().getId())) {
            throw new AccessDeniedException("No autorizado");
        }

        if (compra.getEstado() == TipoEstadoCompra.PENDIENTE
                || compra.getEstado() == TipoEstadoCompra.REEMBOLSADA
                || compra.getEstado() == TipoEstadoCompra.CANCELADA) {
            throw new BusinessException(
                    String.format(
                            "No se puede generar el PDF del pasaje porque la compra está en estado %s",
                            compra.getEstado()
                    )
            );
        }

        List<Pasaje> pasajesConfirmados = compra.getPasajes().stream()
                .filter(p -> p.getEstadoPasaje().equals(TipoEstadoPasaje.CONFIRMADO))
                .toList();

        pasajesConfirmados.forEach(p -> {
            Viaje v = p.getViajeAsiento().getViaje();
            v.getParadas().size();
            v.getParadas().forEach(pr -> pr.getLocalidad().getNombre());
        });

        Map<Long, List<Pasaje>> itinerarios = pasajesConfirmados.stream()
                .collect(Collectors.groupingBy(
                        p -> p.getViajeAsiento().getViaje().getId(),
                        LinkedHashMap::new,
                        Collectors.toList()
                ));

        // Generar PDF en memoria
        return pdfService.generarPdfCompra(compra, itinerarios);
    }

    public byte[] generarPdfCompra(Long compraId) {
        Compra compra = compraRepository.findById(compraId)
                .orElseThrow(() -> new EntityNotFoundException("Compra no encontrada: " + compraId));

        List<Pasaje> pasajesConfirmados = compra.getPasajes().stream()
                .filter(p -> p.getEstadoPasaje().equals(TipoEstadoPasaje.CONFIRMADO))
                .toList();

        pasajesConfirmados.forEach(p -> {
            Viaje v = p.getViajeAsiento().getViaje();
            v.getParadas().size();
            v.getParadas().forEach(pr -> pr.getLocalidad().getNombre());
        });

        Map<Long, List<Pasaje>> itinerarios = pasajesConfirmados.stream()
                .collect(Collectors.groupingBy(
                        p -> p.getViajeAsiento().getViaje().getId(),
                        LinkedHashMap::new,
                        Collectors.toList()
                ));

        // Generar PDF en memoria
        return pdfService.generarPdfCompra(compra, itinerarios);
    }

    @Transactional
    public void reembolsarCompra(Long compraId) {
        Compra compra = compraRepository.findById(compraId)
                .orElseThrow(() -> new EntityNotFoundException("Compra no encontrada: " + compraId));

        if (compra.containsPasajesUsados()) {
            throw new BusinessException("No se puede reembolsar la compra porque contiene pasajes ya usados o cuyo viaje ya cerro su venta. Puede intentar reembolsarlos individualmente.");
        }

        if (compra.getEstado() != TipoEstadoCompra.COMPLETADA &&
                compra.getEstado() != TipoEstadoCompra.PARCIALMENTE_REEMBOLSADA) {
            throw new BusinessException("Solo se puede reembolsar una compra COMPLETADA o PARCIALMENTE_REEMBOLSADA");
        }

        String paymentIntentId = compra.getPaymentIntentId();
        if (paymentIntentId == null) {
            throw new BusinessException("No existe paymentIntent asociado a esta compra");
        }

        // Calcular penalidad por cada pasaje
        BigDecimal totalADevolver = BigDecimal.ZERO;
        BigDecimal montoCompraActual = compra.getPrecioActual();

        // Filtrar solo los pasajes que aún no están DEVUELTOS
        List<Pasaje> pasajesParaProcesar = compra.getPasajes().stream()
                .filter(p -> p.getEstadoPasaje() != TipoEstadoPasaje.DEVUELTO)
                .toList();

        Map<Pasaje, BigDecimal> montoAReembolsarPorPasaje = new LinkedHashMap<>();

        for (Pasaje pasaje : pasajesParaProcesar) {
            // Penalidad de este pasaje
            BigDecimal penalidad = pasajeService.calcularPenalidadPorPasaje(pasaje);
            BigDecimal subtotal = pasaje.getSubtotal();
            BigDecimal montoAReembolsar = subtotal.subtract(penalidad).setScale(2, RoundingMode.HALF_UP);

            System.out.println("penalidad " + penalidad);
            System.out.println("subtotal " + subtotal);
            System.out.println("montoAReembolsar " + montoAReembolsar);
            if (montoAReembolsar.compareTo(BigDecimal.ZERO) < 0) {
                montoAReembolsar = BigDecimal.ZERO;
            }

            totalADevolver = totalADevolver.add(montoAReembolsar);
            montoAReembolsarPorPasaje.put(pasaje, montoAReembolsar);
        }

        try {
            long montoDevolucion = totalADevolver
                    .multiply(java.math.BigDecimal.valueOf(100L))
                    .longValue();

            // Crear refund completo en Stripe
            RefundCreateParams params = RefundCreateParams.builder()
                    .setPaymentIntent(paymentIntentId)
                    .setAmount(montoDevolucion)
                    .build();
            Refund.create(params);

            // Liberar asientos y marcar pasajes como REEMBOLSADO
            List<ViajeAsiento> asientos = pasajesParaProcesar.stream()
                    .map(Pasaje::getViajeAsiento)
                    .peek(a -> a.setEstado(TipoEstadoAsiento.DISPONIBLE))
                    .collect(Collectors.toList());
            viajeAsientoRepository.saveAllAndFlush(asientos);


            // Crear DevolucionPasaje para cada pasaje y marcarlo como DEVUELTO
            List<Pasaje> pasajesActualizados = new ArrayList<>();
            for (Map.Entry<Pasaje, BigDecimal> entry : montoAReembolsarPorPasaje.entrySet()) {
                Pasaje pasaje = entry.getKey();
                BigDecimal montoAReembolsar = entry.getValue();

                pasaje.setEstadoPasaje(TipoEstadoPasaje.DEVUELTO);

                DevolucionPasaje devolucion = new DevolucionPasaje();
                devolucion.setMontoReintegrado(montoAReembolsar);
                devolucion.setFechaDevolucion(LocalDateTime.now());
                devolucion.setPasaje(pasaje);
                pasaje.setDevolucion(devolucion);

                pasajesActualizados.add(pasaje);
            }
            pasajeRepository.saveAllAndFlush(pasajesActualizados);

            // Marcar compra como REEMBOLSADA, actualizar precio total actual de la compra
            BigDecimal nuevoPrecioCompraActual = montoCompraActual.subtract(totalADevolver).setScale(2, RoundingMode.HALF_UP);
            if (nuevoPrecioCompraActual.compareTo(BigDecimal.ZERO) < 0) {
                nuevoPrecioCompraActual = BigDecimal.ZERO;
            }
            compra.setPrecioActual(nuevoPrecioCompraActual);
            compra.setEstado(TipoEstadoCompra.REEMBOLSADA);
            compraRepository.saveAndFlush(compra);

            // Notificacion Push
            String titulo = "🔄 Compra Reembolsada";
            String mensaje = "Tu compra #" + compra.getId() + " ha sido reembolsada.";
            notificacionService.enviarNotificacionPushAsync(compra.getId(), titulo, mensaje);
            // Notificacion Email
            notificacionService.sendCompraReembolsadaEmail(compra.getCliente(), compra, totalADevolver);
            notificacionUsuarioService.guardar(compra.getCliente(), compra.getId(), titulo, mensaje, TipoNotificacion.DEVOLUCION);
            notificacionPublisher.publish(compra.getCliente().getId(), titulo, mensaje);
        } catch (StripeException e) {
            throw new InternalServerErrorException("Error al reembolsar en Stripe: " + e.getMessage());
        }
    }

    private void cancelarAsientosYMarcaCompra(Compra compra) {
        // Liberar asientos
        List<Pasaje> pasajes = pasajeRepository.findByCompraId(compra.getId());
        List<ViajeAsiento> va = pasajes.stream()
                .map(Pasaje::getViajeAsiento)
                .peek(a -> a.setEstado(TipoEstadoAsiento.DISPONIBLE))
                .collect(Collectors.toList());
        viajeAsientoRepository.saveAll(va);

        // Cancelar Pasajes
        pasajes.forEach(pasaje -> pasaje.setEstadoPasaje(TipoEstadoPasaje.CANCELADO));
        pasajeRepository.saveAll(pasajes);

        // Marcar compra CANCELADA
        compra.setEstado(TipoEstadoCompra.CANCELADA);
        compraRepository.save(compra);
    }

    private void aplicarDescuentosPorPasaje(Cliente cliente, List<Pasaje> pasajes) {
        // Obtener porcentaje desde configuración (entero, p.ej. 15 = 15%)
        int pct;
        switch (cliente.getSituacionLaboral()) {
            case ESTUDIANTE ->
                    pct = configuracionSistemaService.getValorConfiguracionInt(CONFIGURACION_DESCUENTO_ESTUDIANTE, 0);
            case JUBILADO ->
                    pct = configuracionSistemaService.getValorConfiguracionInt(CONFIGURACION_DESCUENTO_JUBILADO, 0);
            default ->
                    pct = 0;
        }

        // Convertir a fracción decimal: 15 → 0.15
        BigDecimal porcentaje = BigDecimal.valueOf(pct)
                .divide(BigDecimal.valueOf(100), 4, RoundingMode.HALF_UP);

        pasajes.forEach(p -> {
            BigDecimal precio = p.getPrecio().setScale(2, RoundingMode.HALF_UP);
            BigDecimal descuento = precio
                    .multiply(porcentaje)
                    .setScale(2, RoundingMode.HALF_UP);
            BigDecimal subtotal = precio
                    .subtract(descuento)
                    .setScale(2, RoundingMode.HALF_UP);

            p.setDescuento(descuento);
            p.setSubtotal(subtotal);
        });
    }

    private Parada findParada(Viaje viaje, Long localidadId) {
        return viaje.getParadas().stream()
                .filter(p -> p.getLocalidad().getId().equals(localidadId))
                .findFirst()
                .orElseThrow(() -> new EntityNotFoundException("Parada no encontrada: " + localidadId));
    }

    private Pasaje buildPasaje(ViajeAsiento va, Long oriId, Long destId) {
        Parada ori  = findParada(va.getViaje(), oriId);
        Parada dest = findParada(va.getViaje(), destId);

        BigDecimal precio = va.getViaje()
                .calcularPrecioEntre(ori, dest);

        return Pasaje.builder()
                .viajeAsiento(va)
                .paradaOrigen(ori)
                .paradaDestino(dest)
                .estadoPasaje(TipoEstadoPasaje.PENDIENTE)
                .precio(precio)
                .build();
    }

    private Parada validateParadaEnViaje(Viaje viaje, Long localidadId) {
        return viaje.getParadas().stream()
                .filter(p -> p.getLocalidad().getId().equals(localidadId))
                .findFirst()
                .orElseThrow(() -> new BusinessException(
                        "La localidad " + localidadId +
                                " no figura como parada del viaje " + viaje.getId()));
    }

    // Estadísticas
    // 17 - Obtener compras por cliente (paginado + ordenable)
    public Page<EstadisticaClienteComprasDto> obtenerComprasClientesPageable(
            LocalDate fechaInicio, LocalDate fechaFin, String ordenarPor, boolean ascendente, Pageable pageable
    ) {
        LocalDateTime desde = (fechaInicio != null) ? fechaInicio.atStartOfDay() : LocalDate.of(2000, 1, 1).atStartOfDay();
        LocalDateTime hasta = (fechaFin != null) ? fechaFin.atTime(LocalTime.MAX) : LocalDate.now().atTime(LocalTime.MAX);

        List<EstadisticaClienteComprasDto> lista = compraRepository
                .obtenerEstadisticasComprasClientes(desde, hasta)
                .stream()
                .map(obj -> new EstadisticaClienteComprasDto(
                        (String) obj[0],
                        ((Number) obj[1]).longValue(),
                        (BigDecimal) obj[2]
                ))
                .toList();

        Comparator<EstadisticaClienteComprasDto> comparator;
        switch (ordenarPor) {
            case "cantidadPasajes" -> comparator = Comparator.comparing(EstadisticaClienteComprasDto::getCantidadPasajes);
            case "totalGastado" -> comparator = Comparator.comparing(EstadisticaClienteComprasDto::getTotalGastado);
            case "email" -> comparator = Comparator.comparing(EstadisticaClienteComprasDto::getEmail);
            default -> comparator = Comparator.comparing(EstadisticaClienteComprasDto::getTotalGastado);
        }

        if (!ascendente) {
            comparator = comparator.reversed();
        }

        List<EstadisticaClienteComprasDto> ordenada = lista.stream()
                .sorted(comparator)
                .toList();

        int start = (int) pageable.getOffset();
        int end = Math.min(start + pageable.getPageSize(), ordenada.size());
        List<EstadisticaClienteComprasDto> subLista = ordenada.subList(start, end);

        return new PageImpl<>(subLista, pageable, ordenada.size());
    }

    // 20, 21 - Exportar  compras por cliente (sin paginar)
    public List<EstadisticaClienteComprasDto> obtenerComprasClientes(
            LocalDate fechaInicio, LocalDate fechaFin
    ) {
        LocalDateTime desde = (fechaInicio != null) ? fechaInicio.atStartOfDay() : LocalDate.of(2000, 1, 1).atStartOfDay();
        LocalDateTime hasta = (fechaFin != null) ? fechaFin.atTime(LocalTime.MAX) : LocalDate.now().atTime(LocalTime.MAX);

        return compraRepository.obtenerEstadisticasComprasClientes(desde, hasta).stream()
                .map(obj -> new EstadisticaClienteComprasDto(
                        (String) obj[0],
                        ((Number) obj[1]).longValue(),
                        (BigDecimal) obj[2]
                ))
                .toList();
    }
}
