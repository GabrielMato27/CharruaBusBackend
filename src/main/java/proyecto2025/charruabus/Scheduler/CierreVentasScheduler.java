package proyecto2025.charruabus.Scheduler;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import proyecto2025.charruabus.Model.Compra;
import proyecto2025.charruabus.Model.Viaje;
import proyecto2025.charruabus.Repository.CompraRepository;
import proyecto2025.charruabus.Repository.ViajeRepository;
import proyecto2025.charruabus.Service.CompraService;
import proyecto2025.charruabus.Service.ConfiguracionSistemaService;
import proyecto2025.charruabus.Type.TipoCancelacionCompra;
import proyecto2025.charruabus.Type.TipoEstadoCompra;
import proyecto2025.charruabus.Type.TipoEstadoPasaje;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class CierreVentasScheduler {
    private final ConfiguracionSistemaService configuracionService;
    private final CompraService compraService;
    private final ViajeRepository viajeRepository;
    private final CompraRepository compraRepository;

    private static final String CONFIGURACION_CIERRE_DE_VENTAS = "tiempo_cierre_ventas";

    @Scheduled(cron = "${scheduler.cierre-ventas.cron}")
    @Transactional
    public void cerrarVentasAutomaticamente() {
        log.info(
                "Comienza scheduler cierre de ventas: {}",
                Instant.now()
        );

        int minutosParaCierre = configuracionService.getValorConfiguracionInt(CONFIGURACION_CIERRE_DE_VENTAS, 15);

        LocalDateTime fechaLimite = LocalDateTime.now().plusMinutes(minutosParaCierre);

        // Viajes que siguen vendibles y ya están dentro del margen
        List<Viaje> viajesPorComenzar = viajeRepository.findByVentaDisponibleTrueAndFechaHoraSalidaLessThanEqual(fechaLimite);

        if (viajesPorComenzar.isEmpty()) {
            return;
        }

        viajesPorComenzar.forEach(v -> v.setVentaDisponible(false));
        viajeRepository.saveAll(viajesPorComenzar);

        List<Long> viajeIds = viajesPorComenzar.stream()
                .map(Viaje::getId)
                .toList();

        // Buscar compras PENDIENTE de esos viajes
        List<Compra> pendientes = compraRepository.findPendientesPorViajes(TipoEstadoCompra.PENDIENTE, viajeIds);

        pendientes.forEach(compra -> {
            try {
                compraService.cancelarCompra(
                        compra.getOrderId(),
                        TipoCancelacionCompra.AUTOMATICA
                );
            } catch (Exception ex) {
                log.error(
                        "Error cancelando compra {}: {}",
                        compra.getOrderId(),
                        ex.getMessage(),
                        ex
                );
            }
        });

        // Enviar recordatorios a los pasajeros confirmados de cada viaje
        for (Long viajeId : viajeIds) {
            List<Compra> comprasARecordar = compraRepository.findComprasConPasajesConfirmados(
                    TipoEstadoCompra.COMPLETADA,
                    TipoEstadoPasaje.CONFIRMADO,
                    List.of(viajeId)
            );
            for (Compra compra : comprasARecordar) {
                try {
                    compraService.enviarRecordatorioViaje(compra, viajeId);
                } catch (Exception ex) {
                    log.error("Error enviando recordatorio para compra {} (viaje {}): {}",
                            compra.getOrderId(), viajeId, ex.getMessage(), ex);
                }
            }
        }

        log.info(
                "Se cerraron: {} viajes para venta a las {}",
                viajesPorComenzar.size(),
                LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME)
        );

    }
}
