package proyecto2025.charruabus.Repository;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import proyecto2025.charruabus.Model.*;
import proyecto2025.charruabus.Type.TipoDepartamento;
import proyecto2025.charruabus.Type.TipoEstadoAsiento;
import proyecto2025.charruabus.Type.TipoMovimientoOmnibus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@TestPropertySource(properties = {
        "BASE_URL=http://localhost:8080",
        "URL_FRONT=http://localhost:4200"
})
@DirtiesContext(classMode = DirtiesContext.ClassMode.BEFORE_CLASS)
class ViajeAsientoRepositoryLockTest {

    @Autowired
    private ViajeAsientoRepository viajeAsientoRepository;

    @Autowired
    private OmnibusRepository omnibusRepository;

    @Autowired
    private AsientoRepository asientoRepository;

    @Autowired
    private LocalidadRepository localidadRepository;

    @Autowired
    private MovimientoOmnibusRepository movimientoOmnibusRepository;

    @Autowired
    private ViajeRepository viajeRepository;

    @Autowired
    private PlatformTransactionManager transactionManager;

    private LocalDateTime now() {
        return LocalDateTime.now().withNano(0);
    }

    private Omnibus crearOmnibus(String matricula, int cantidadAsientos) {
        Omnibus omnibus = omnibusRepository.save(Omnibus.builder()
                .matricula(matricula)
                .cantidadAsientos(cantidadAsientos)
                .activo(true)
                .build());

        List<Asiento> asientos = new ArrayList<>();
        for (int i = 1; i <= cantidadAsientos; i++) {
            Asiento asiento = asientoRepository.save(Asiento.builder()
                    .numero(i)
                    .omnibus(omnibus)
                    .build());
            asientos.add(asiento);
        }

        omnibus.setAsientos(asientos);

        return omnibus;
    }

    private Localidad crearLocalidad(String nombre, TipoDepartamento depto) {
        return localidadRepository.save(Localidad.builder()
                .nombre(nombre)
                .departamento(depto)
                .build());
    }

    private MovimientoOmnibus crearMovimiento(Omnibus omnibus, Localidad origen, Localidad destino) {
        return movimientoOmnibusRepository.save(MovimientoOmnibus.builder()
                .omnibus(omnibus)
                .tipo(TipoMovimientoOmnibus.VIAJE)
                .fechaInicio(now())
                .fechaFin(now().plusDays(1))
                .origen(origen)
                .destino(destino)
                .build());
    }

    private Viaje crearViaje(MovimientoOmnibus movimiento) {
        return viajeRepository.save(Viaje.builder()
                .movimiento(movimiento)
                .fechaHoraSalida(now().plusHours(2))
                .fechaHoraLlegada(now().plusHours(5))
                .precio(BigDecimal.valueOf(1200))
                .cantidadPasajesVendibles(3)
                .ventaDisponible(true)
                .build());
    }

    private void asignarAsientosAlViaje(Viaje viaje, Omnibus omnibus) {
        omnibus.getAsientos().forEach(a -> {
            viajeAsientoRepository.save(ViajeAsiento.builder()
                    .viaje(viaje)
                    .asiento(a)
                    .estado(TipoEstadoAsiento.DISPONIBLE)
                    .build());
        });
    }

    @Test
    void testFindAndLockDisponiblesConBloqueoReal() throws Exception {
        Omnibus omnibus = crearOmnibus("BUS-" + UUID.randomUUID(), 5);
        Localidad origen = crearLocalidad("Orig", TipoDepartamento.ARTIGAS);
        Localidad destino = crearLocalidad("Dest", TipoDepartamento.CANELONES);
        MovimientoOmnibus movimiento = crearMovimiento(omnibus, origen, destino);
        Viaje viaje = crearViaje(movimiento);
        asignarAsientosAlViaje(viaje, omnibus);

        List<Integer> numeros = List.of(1, 2, 3);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch bloqueado = new CountDownLatch(1);
        CountDownLatch continuar = new CountDownLatch(1);

        executor.submit(() -> {
            TransactionTemplate tx1 = new TransactionTemplate(transactionManager);
            tx1.executeWithoutResult(status -> {
                System.out.println(">> Hilo 1 bloquea");
                List<ViajeAsiento> locked = viajeAsientoRepository.findAndLockDisponibles(viaje.getId(), numeros);
                bloqueado.countDown();
                try {
                    continuar.await(); 
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            });
        });

        Future<Boolean> result = executor.submit(() -> {
            bloqueado.await();
            System.out.println(">> Hilo 2 intenta acceder");
            TransactionTemplate tx2 = new TransactionTemplate(transactionManager);
            tx2.setTimeout(2);

            try {
                tx2.executeWithoutResult(status -> {
                    viajeAsientoRepository.findAndLockDisponibles(viaje.getId(), numeros);
                });
                return false;
            } catch (Exception e) {
                System.out.println(">> Excepción esperada: " + e.getMessage());
                return true; 
            }
        });

        try {
            assertThat(result.get(5, TimeUnit.SECONDS)).isTrue();
        } finally {
            continuar.countDown();
            executor.shutdown();
        }
    }

    @Test
    void testLockImpideUpdateSimultaneo() throws Exception {
        Omnibus omnibus = crearOmnibus("BUS-" + UUID.randomUUID(), 5);
        Localidad origen = crearLocalidad("Orig", TipoDepartamento.ARTIGAS);
        Localidad destino = crearLocalidad("Dest", TipoDepartamento.CANELONES);
        MovimientoOmnibus movimiento = crearMovimiento(omnibus, origen, destino);
        Viaje viaje = crearViaje(movimiento);
        asignarAsientosAlViaje(viaje, omnibus);

        Integer numero = 2;
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch bloqueado = new CountDownLatch(1);
        CountDownLatch continuar = new CountDownLatch(1);

        executor.submit(() -> {
            TransactionTemplate tx1 = new TransactionTemplate(transactionManager);
            tx1.executeWithoutResult(status -> {
                viajeAsientoRepository.findAndLockDisponibles(viaje.getId(), List.of(numero));
                bloqueado.countDown();
                try {
                    continuar.await();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            });
        });

        Future<Boolean> resultado = executor.submit(() -> {
            bloqueado.await(); 

            TransactionTemplate tx2 = new TransactionTemplate(transactionManager);
            tx2.setTimeout(2); 

            try {
                tx2.executeWithoutResult(status -> {
                    ViajeAsiento asiento = viajeAsientoRepository.findAndLockDisponibles(viaje.getId(), List.of(numero))
                            .get(0);
                    asiento.setEstado(TipoEstadoAsiento.RESERVADO);
                    viajeAsientoRepository.save(asiento);
                });
                return false;
            } catch (Exception e) {
                return true;
            }
        });

        assertThat(resultado.get(10, TimeUnit.SECONDS)).isTrue();
        continuar.countDown(); 
        executor.shutdown();
    }

}
