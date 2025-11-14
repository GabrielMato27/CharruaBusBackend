package proyecto2025.charruabus.Service;

import com.stripe.model.Refund;
import com.stripe.param.RefundCreateParams;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import proyecto2025.charruabus.Dto.Estadisticas.EstadisticaPasajeDto;
import proyecto2025.charruabus.Dto.Pasaje.FiltroBusquedaPasajeDto;
import proyecto2025.charruabus.Dto.Pasaje.FiltroPasajeViajeDto;
import proyecto2025.charruabus.Dto.Pasaje.PasajeDto;
import proyecto2025.charruabus.Exception.BusinessException;
import proyecto2025.charruabus.Exception.InternalServerErrorException;
import proyecto2025.charruabus.Model.*;
import proyecto2025.charruabus.Publisher.NotificacionPublisher;
import proyecto2025.charruabus.Repository.*;
import proyecto2025.charruabus.Type.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class PasajeService {
    private final PasajeRepository pasajeRepository;
    private final PdfService pdfService;
    private final CompraRepository compraRepository;
    private final UsuarioRepository usuarioRepository;
    private final ViajeRepository viajeRepository;
    private final ViajeAsientoRepository viajeAsientoRepository;
    private final NotificacionService notificacionService;
    private final ConfiguracionSistemaService configuracionSistemaService;
    private final NotificacionUsuarioService notificacionUsuarioService;
    public final NotificacionPublisher notificacionPublisher;

    private static final String CONFIGURACION_HORAS_PENALIZACION = "horas_penalizacion";
    private static final String CONFIGURACION_PORCENTAJE_PENALIZACION = "penalizacion_porcentaje";

    public byte[] generarPasajePdf(Long pasajeId, String actorUsername) throws AccessDeniedException {
        Pasaje pasaje = pasajeRepository.findById(pasajeId)
                .orElseThrow(() -> new EntityNotFoundException("Pasaje no encontrado: " + pasajeId));

        Usuario actor = usuarioRepository
                .findByEmail(actorUsername)
                .orElseThrow(() -> new EntityNotFoundException("Usuario no encontrado: " + actorUsername));

        if (actor.getRol() == TipoRol.CLIENTE && !actor.getId().equals(pasaje.getCompra().getCliente().getId())) {
            throw new AccessDeniedException("No autorizado");
        }

        if (pasaje.getEstadoPasaje() != TipoEstadoPasaje.CONFIRMADO) {
            throw new BusinessException(
                    String.format(
                            "No se puede generar el PDF del pasaje porque el estado del pasaje es %s",
                            pasaje.getEstadoPasaje()
                    )
            );
        }

        Long compraId = pasaje.getCompra().getId();
        Compra compra = compraRepository.findById(compraId)
                .orElseThrow(() -> new EntityNotFoundException("Compra no encontrada: " + compraId));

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

        // Generar PDF en memoria
        return pdfService.generarPdfPasaje(compra, pasaje);
    }

    public Page<PasajeDto> obtenerHistorialPasajes(
            Long clienteId,String actorUsername,FiltroBusquedaPasajeDto filtro,Pageable pageable
    ) throws AccessDeniedException {
        Usuario actor = usuarioRepository
                .findByEmail(actorUsername)
                .orElseThrow(() -> new EntityNotFoundException("Usuario no encontrado: " + actorUsername));

        if (actor.getRol() == TipoRol.CLIENTE && !actor.getId().equals(clienteId)) {
            throw new AccessDeniedException("No autorizado");
        }

        Page<Pasaje> pageEntidades = pasajeRepository.buscarPorClienteConFiltros(
                clienteId,
                filtro.getEstados(),
                filtro.getFechaDesde(),
                filtro.getFechaHasta(),
                filtro.getOrigenId(),
                filtro.getDestinoId(),
                pageable
        );

        return pageEntidades.map(DtoService::pasajeToDto);
    }

    public Page<PasajeDto> obtenerPasajesPorViaje(
            Long viajeId,FiltroPasajeViajeDto filtro,Pageable pageable
    ) {
        if (!viajeRepository.existsById(viajeId)) {
            throw new EntityNotFoundException("No se encontró ningún viaje con ID: " + viajeId);
        }

        LocalDate fechaDesde = filtro.getFechaDesde() != null
                ? filtro.getFechaDesde().toLocalDate()
                : null;

        LocalDate fechaHasta = filtro.getFechaHasta() != null
                ? filtro.getFechaHasta().toLocalDate()
                : null;

        Integer numeroAsiento = null;
        if (filtro.getNumeroAsiento() != 0) {
            numeroAsiento = Integer.valueOf(filtro.getNumeroAsiento());
        }

        Page<Pasaje> pagePasajes = pasajeRepository.findByViajeIdConFiltros(
                viajeId,
                numeroAsiento,
                filtro.getEstados(),
                fechaDesde,
                fechaHasta,
                filtro.getOrigenId(),
                filtro.getDestinoId(),
                pageable
        );

        return pagePasajes.map(DtoService::pasajeToDto);
    }

    @Transactional
    public void reembolsarPasaje(Long pasajeId) {
        Pasaje pasaje = pasajeRepository.findById(pasajeId)
                .orElseThrow(() -> new EntityNotFoundException("Pasaje no encontrado: " + pasajeId));

        // Ya está reembolsado
        if (pasaje.getEstadoPasaje() == TipoEstadoPasaje.DEVUELTO) throw new BusinessException("No se puede reembolsar un pasaje ya devuelto.");

        if (pasaje.isUsado()) throw new BusinessException("No se puede reembolsar un pasaje cuyo viaje ya paso o no esta disponible para la venta.");

        Compra compra = pasaje.getCompra();
        if (compra.getEstado() != TipoEstadoCompra.COMPLETADA &&
                compra.getEstado() != TipoEstadoCompra.PARCIALMENTE_REEMBOLSADA) {
            throw new BusinessException("Solo se puede reembolsar pasajes de una compra COMPLETADA o PARCIALMENTE_REEMBOLSADA");
        }

        String paymentIntentId = compra.getPaymentIntentId();
        if (paymentIntentId == null) throw new BusinessException("No existe paymentIntent asociado a esta compra");

        BigDecimal penalidad = calcularPenalidadPorPasaje(pasaje);
        BigDecimal subtotal = pasaje.getSubtotal();
        BigDecimal montoConPenalidad = subtotal.subtract(penalidad);

        if (montoConPenalidad.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException("La penalidad (" + penalidad + " UYU) bordea o supera el subtotal, no puede reembolsarse.");
        }

        // Calcular monto del reembolso en centavos (moneda mínima)
        long montoDevolucion = montoConPenalidad
                .multiply(java.math.BigDecimal.valueOf(100L))
                .longValue();

        try {
            // Emitir refund parcial en Stripe
            RefundCreateParams params = RefundCreateParams.builder()
                    .setPaymentIntent(paymentIntentId)
                    .setAmount(montoDevolucion)
                    .build();
            Refund.create(params);

            // Liberar asiento y marcar pasaje como REEMBOLSADO
            ViajeAsiento asiento = pasaje.getViajeAsiento();
            asiento.setEstado(TipoEstadoAsiento.DISPONIBLE);
            viajeAsientoRepository.saveAndFlush(asiento);

            // Crear Devolucion Pasaje
            DevolucionPasaje devolucion = DevolucionPasaje.builder()
                    .montoReintegrado(montoConPenalidad)
                    .fechaDevolucion(LocalDateTime.now())
                    .pasaje(pasaje)
                    .build();

            pasaje.setDevolucion(devolucion);
            pasaje.setEstadoPasaje(TipoEstadoPasaje.DEVUELTO);
            pasajeRepository.saveAndFlush(pasaje);

            // Actualizar precioActual de la compra: restar el subtotal del pasaje
            BigDecimal nuevoTotal = compra.getPrecioActual()
                    .subtract(montoConPenalidad)
                    .setScale(2, java.math.RoundingMode.HALF_UP);
            if (nuevoTotal.compareTo(java.math.BigDecimal.ZERO) < 0) {
                nuevoTotal = java.math.BigDecimal.ZERO;
            }
            compra.setPrecioActual(nuevoTotal);

            // Si con este reembolso todos los pasajes ya estaban reembolsados, marcamos compra como REEMBOLSADA
            boolean quedanSinReembolsar = pasajeRepository.findByCompraId(compra.getId()).stream()
                    .anyMatch(p -> p.getEstadoPasaje() != TipoEstadoPasaje.DEVUELTO);

            if (quedanSinReembolsar) {
                compra.setEstado(TipoEstadoCompra.PARCIALMENTE_REEMBOLSADA);
            } else {
                compra.setEstado(TipoEstadoCompra.REEMBOLSADA);
            }
            compraRepository.saveAndFlush(compra);

            // Enviar Notificaciones
            String titulo = "🔄 Pasaje Reembolsado";
            String mensaje = "El pasaje #: " + pasaje.getId() + " de la compra # " + compra.getId() + " ha sido reembolsado.";
            notificacionUsuarioService.guardar(compra.getCliente(), compra.getId(), titulo, mensaje, TipoNotificacion.DEVOLUCION);
            notificacionPublisher.publish(compra.getCliente().getId(), titulo, mensaje);
            notificacionService.enviarNotificacionPushAsync(compra.getId(), titulo, mensaje);

            // Notificacion Email
            notificacionService.sendPasajeReembolsadoEmail(
                    compra.getCliente(),
                    pasaje,
                    montoConPenalidad
            );

        } catch (com.stripe.exception.StripeException e) {
            throw new InternalServerErrorException("Error al reembolsar pasaje en Stripe: " + e.getMessage());
        }
    }

    public BigDecimal calcularPenalidadPorPasaje(Pasaje pasaje) {
        int horasLimite = configuracionSistemaService.getValorConfiguracionInt(CONFIGURACION_HORAS_PENALIZACION, 24);
        int porcentaje = configuracionSistemaService.getValorConfiguracionInt(CONFIGURACION_PORCENTAJE_PENALIZACION, 20);

        LocalDateTime ahora = LocalDateTime.now();
        LocalDateTime horaSalida = pasaje.getViajeAsiento().getViaje().getFechaHoraSalida();

        long horasFaltantes = Duration.between(ahora, horaSalida).toHours();

        if (horasFaltantes >= 0 && horasFaltantes < horasLimite) {
            BigDecimal subtotal = pasaje.getSubtotal();
            BigDecimal penalidad = subtotal
                    .multiply(BigDecimal.valueOf(porcentaje))
                    .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
            return penalidad;
        }

        return BigDecimal.ZERO;
    }

    private LocalDateTime obtenerDesde(LocalDate fechaInicio) {
        return (fechaInicio != null)
                ? fechaInicio.atStartOfDay()
                : LocalDate.of(2000, 1, 1).atStartOfDay();
    }

    private LocalDateTime obtenerHasta(LocalDate fechaFin) {
        return (fechaFin != null)
                ? fechaFin.atTime(LocalTime.MAX)
                : LocalDate.now().atTime(LocalTime.MAX);
    }

    // Estadísticas
    // ENDPOINTS 10, 11 y 12
    public EstadisticaPasajeDto obtenerEstadisticaPasajes(
            LocalDate fechaInicio, LocalDate fechaFin, TipoDepartamento origen, TipoDepartamento destino
    ) {
        LocalDateTime desde = obtenerDesde(fechaInicio);
        LocalDateTime hasta = obtenerHasta(fechaFin);

        long vendidos = pasajeRepository.contarTotalPasajesVendidos(desde, hasta, origen, destino);
        long devueltos = pasajeRepository.contarTotalPasajesDevueltos(desde, hasta, origen, destino);
        long asientosVendibles = viajeRepository.contarTotalAsientosVendibles(desde, hasta, origen, destino);

        double total = vendidos + devueltos;
        double tasaVenta = asientosVendibles == 0 ? 0 : (vendidos * 100.0) / asientosVendibles;
        double tasaDevolucion = total == 0 ? 0 : (devueltos * 100.0) / total;

        String labelDestino = (destino != null) ? destino.name() : "TODOS";
        return new EstadisticaPasajeDto(labelDestino, vendidos, devueltos, tasaVenta, tasaDevolucion);
    }

    // ENDPOINT 13
    public Page<EstadisticaPasajeDto> obtenerAgrupadosPorDepartamentoPageable(
            LocalDate fechaInicio, LocalDate fechaFin, TipoDepartamento origen, TipoDepartamento destino,String ordenarPor, boolean ascendente,Pageable pageable
    ) {
        LocalDateTime desde = obtenerDesde(fechaInicio);
        LocalDateTime hasta = obtenerHasta(fechaFin);

        if (origen != null && destino != null) {
            EstadisticaPasajeDto unica = obtenerEstadisticaPasajes(fechaInicio, fechaFin, origen, destino);
            return new PageImpl<>(List.of(unica), pageable, 1);
        }

        if (origen != null) {
            return pasajeRepository.contarAgrupadoPorDestinoPageable(desde, hasta, origen, ordenarPor, ascendente, pageable);
        }

        EstadisticaPasajeDto dto = obtenerEstadisticaPasajes(fechaInicio, fechaFin, null, null);
        return new PageImpl<>(List.of(dto), pageable, 1);
    }

    // ENDPOINTS 14 y 15
    public List<EstadisticaPasajeDto> obtenerAgrupadosPorDepartamentoOrdenado(
            LocalDate fechaInicio, LocalDate fechaFin, TipoDepartamento origen, TipoDepartamento destino,String ordenarPor, boolean ascendente
    ) {
        LocalDateTime desde = obtenerDesde(fechaInicio);
        LocalDateTime hasta = obtenerHasta(fechaFin);

        if (origen != null && destino != null) {
            EstadisticaPasajeDto unica = obtenerEstadisticaPasajes(fechaInicio, fechaFin, origen, destino);
            return List.of(unica);
        }

        if (origen != null) {
            return pasajeRepository.contarAgrupadoPorDestinoOrdenado(desde, hasta, origen, ordenarPor, ascendente);
        }

        EstadisticaPasajeDto dto = obtenerEstadisticaPasajes(fechaInicio, fechaFin, null, null);
        return List.of(dto);
    }

    public PasajeDto obtenerDetallePasaje(Long pasajeId, String actorUsername) throws AccessDeniedException {
        Pasaje pasaje = pasajeRepository.findById(pasajeId)
                .orElseThrow(() -> new EntityNotFoundException("Pasaje no encontrado: " + pasajeId));

        Usuario actor = usuarioRepository
                .findByEmail(actorUsername)
                .orElseThrow(() -> new EntityNotFoundException("Usuario no encontrado: " + actorUsername));

        if (actor.getRol() == TipoRol.CLIENTE && !actor.getId().equals(pasaje.getCompra().getCliente().getId())) {
            throw new AccessDeniedException("No autorizado");
        }

        return DtoService.pasajeToDto(pasaje);
    }
}
