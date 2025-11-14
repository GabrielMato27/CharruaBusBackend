package proyecto2025.charruabus.Scheduler;

import com.stripe.model.checkout.Session;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import proyecto2025.charruabus.Model.Compra;
import proyecto2025.charruabus.Repository.CompraRepository;
import proyecto2025.charruabus.Service.CompraService;
import proyecto2025.charruabus.Service.ConfiguracionSistemaService;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class CierreComprasScheduler {
    private final ConfiguracionSistemaService configuracionService;
    private final CompraService compraService;
    private final CompraRepository compraRepository;

    private static final String CONFIGURACION_CIERRE_DE_VENTAS = "tiempo_cierre_ventas";

    @Scheduled(cron = "${scheduler.cierre-compras.cron}")
    @Transactional
    public void cerrarComprasAutomaticamente() {
        log.info(
                "Comienza scheduler cierre de compras: {}",
                Instant.now()
        );

        LocalDateTime haceMediaHora = LocalDateTime.now().minusMinutes(15);

        List<Compra> expiradas = compraRepository.findComprasPendientesExpiradas(haceMediaHora);
        List<Compra> updated = new ArrayList<>();

        for (Compra compra : expiradas) {
            try {
                Session session = Session.retrieve(compra.getOrderId());

                if ("expired".equals(session.getStatus()) || !"paid".equals(session.getPaymentStatus())) {
                    session.expire();
                    compraService.cancelarCompraPorSession(compra.getOrderId());
                    updated.add(compra);
                }
            } catch (Exception e) {
                log.error("Error consultando Stripe para compra " + compra.getId() + ": " + e.getMessage());
            }
        }

        log.info(
                "Se cancelaron: {} compras {}",
                updated.size(),
                LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME)
        );

    }
}
