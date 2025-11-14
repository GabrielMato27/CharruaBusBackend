package proyecto2025.charruabus.Repository;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.test.annotation.DirtiesContext;
import proyecto2025.charruabus.Model.*;
import proyecto2025.charruabus.Type.TipoDepartamento;
import proyecto2025.charruabus.Type.TipoEstadoAsiento;
import proyecto2025.charruabus.Type.TipoMovimientoOmnibus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@DirtiesContext(classMode = DirtiesContext.ClassMode.BEFORE_CLASS)
class ViajeAsientoRepositoryTest {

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
    void testFindAndLockDisponibles() {
        Omnibus omnibus = crearOmnibus("BUS-" + UUID.randomUUID(), 5);
        Localidad origen = crearLocalidad("Orig", TipoDepartamento.ARTIGAS);
        Localidad destino = crearLocalidad("Dest", TipoDepartamento.CANELONES);
        MovimientoOmnibus movimiento = crearMovimiento(omnibus, origen, destino);
        Viaje viaje = crearViaje(movimiento);
        asignarAsientosAlViaje(viaje, omnibus);

        List<Integer> numeros = List.of(1, 3, 5);

        List<ViajeAsiento> disponibles = viajeAsientoRepository.findAndLockDisponibles(viaje.getId(), numeros);

        assertThat(disponibles).hasSize(3);
        assertThat(disponibles)
                .extracting(a -> a.getAsiento().getNumero())
                .containsExactlyInAnyOrder(1, 3, 5);
    }

    @Test
    void testFindByViajeIdAndOmnibusId() {
        Omnibus omnibus = crearOmnibus("BUS-" + UUID.randomUUID(), 4);
        Localidad origen = crearLocalidad("Orig", TipoDepartamento.FLORES);
        Localidad destino = crearLocalidad("Dest", TipoDepartamento.ROCHA);
        MovimientoOmnibus movimiento = crearMovimiento(omnibus, origen, destino);
        Viaje viaje = crearViaje(movimiento);
        asignarAsientosAlViaje(viaje, omnibus);

        List<ViajeAsiento> resultado = viajeAsientoRepository.findByViajeIdAndOmnibusId(viaje.getId(), omnibus.getId());

        assertThat(resultado).hasSize(4);
        assertThat(resultado).allMatch(va -> va.getViaje().getId().equals(viaje.getId()));
        assertThat(resultado).allMatch(va -> va.getAsiento().getOmnibus().getId().equals(omnibus.getId()));
    }

    @Test
    void testLockParcialSoloAsientosDisponibles() {
        Omnibus omnibus = crearOmnibus("BUS-" + UUID.randomUUID(), 5);
        Localidad origen = crearLocalidad("Orig", TipoDepartamento.ARTIGAS);
        Localidad destino = crearLocalidad("Dest", TipoDepartamento.CANELONES);
        MovimientoOmnibus movimiento = crearMovimiento(omnibus, origen, destino);
        Viaje viaje = crearViaje(movimiento);
        asignarAsientosAlViaje(viaje, omnibus);

        ViajeAsiento asiento2 = viajeAsientoRepository.findAll().stream()
                .filter(va -> va.getAsiento().getNumero() == 2)
                .findFirst().orElseThrow();
        asiento2.setEstado(TipoEstadoAsiento.RESERVADO);
        viajeAsientoRepository.save(asiento2);

        List<Integer> numerosSolicitados = List.of(1, 2, 3); 

        List<ViajeAsiento> resultado = viajeAsientoRepository.findAndLockDisponibles(viaje.getId(), numerosSolicitados);


        assertThat(resultado).hasSize(2);
        assertThat(resultado)
                .extracting(va -> va.getAsiento().getNumero())
                .containsExactlyInAnyOrder(1, 3);
    }
}
